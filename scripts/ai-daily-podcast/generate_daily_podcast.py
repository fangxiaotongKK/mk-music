#!/usr/bin/env python3
"""
MK 每日 AI 科技早报 · Dual-Host Deep Chinese AI & LLM Daily Podcast Generator

Pipeline:
1. Concurrently fetches 30+ domestic & global AI / LLM / Tech RSS feeds (past 36h window).
2. Prompts the latest Gemini frontier model (gemini-3.8-flash -> gemini-4-hydrogen -> fallback chain)
   to curate top domestic & international AI news and write a deep, natural 7-10 min dual-host
   Chinese podcast conversation between 林澈 (male) and 苏晚 (female).
3. Synthesizes each turn via Microsoft Edge Neural TTS (zh-CN-YunxiNeural & zh-CN-XiaoxiaoNeural),
   stitches with subtle studio intro/outro chords + natural pacing + EBU R128 loudness normalization
   via ffmpeg, and generates a synced .lrc transcript.
4. Publishes MP3, LRC, cover.jpg, episodes.json, and RSS 2.0 feed.xml to Supabase Storage
   (direct proxy-free playback in mainland China), rolling the newest 60 episodes.
"""

import asyncio
import concurrent.futures
import email.utils
import html
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple
from xml.sax.saxutils import escape as xml_escape

import edge_tts
import feedparser
import requests
from mutagen.mp3 import MP3

BEIJING_TZ = timezone(timedelta(hours=8))
WEEKDAY_CN = ["星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"]

# Voices: calm insightful male + lively sharp female
HOST_VOICES = {
    "林澈": {"voice": "zh-CN-YunxiNeural", "rate": "+3%", "pitch": "+0Hz"},
    "苏晚": {"voice": "zh-CN-XiaoxiaoNeural", "rate": "+4%", "pitch": "+0Hz"},
}

GEMINI_MODEL_CHAIN = [
    "gemini-3.8-flash",
    "gemini-3.7-flash",
    "gemini-3.6-flash",
    "gemini-3.5-flash",
    "gemini-4-hydrogen",
    "gemini-3.5-flash-lite",
    "gemini-flash-latest",
]

# Curated high-signal domestic + global AI & LLM RSS feeds
AI_RSS_FEEDS: List[Tuple[str, str, str]] = [
    # Domestic China AI & Tech
    ("机器之心", "国内", "https://www.jiqizhixin.com/rss"),
    ("量子位", "国内", "https://www.qbitai.com/feed"),
    ("36氪", "国内", "https://36kr.com/feed"),
    ("极客公园", "国内", "https://www.geekpark.net/rss"),
    ("爱范儿", "国内", "https://www.ifanr.com/feed"),
    ("少数派", "国内", "https://sspai.com/feed"),
    ("InfoQ中文", "国内", "https://www.infoq.cn/feed"),
    ("虎嗅", "国内", "https://www.huxiu.com/rss/0.xml"),
    # Global AI Labs & Frontier Engineering
    ("OpenAI News", "海外", "https://openai.com/news/rss.xml"),
    ("Google AI Blog", "海外", "https://blog.google/technology/ai/rss/"),
    ("Google DeepMind", "海外", "https://deepmind.google/blog/rss.xml"),
    ("Hugging Face Blog", "海外", "https://huggingface.co/blog/feed.xml"),
    ("Anthropic News", "海外", "https://www.anthropic.com/news/rss.xml"),
    ("NVIDIA Blog", "海外", "https://blogs.nvidia.com/feed/"),
    ("Microsoft AI", "海外", "https://blogs.microsoft.com/ai/feed/"),
    ("Simon Willison", "海外", "https://simonwillison.net/atom/everything/"),
    ("GitHub Blog", "海外", "https://github.blog/feed/"),
    # Global AI & Tech Media
    ("TechCrunch AI", "海外", "https://techcrunch.com/category/artificial-intelligence/feed/"),
    ("The Verge AI", "海外", "https://www.theverge.com/rss/ai-artificial-intelligence/index.xml"),
    ("Ars Technica AI", "海外", "https://feeds.arstechnica.com/arstechnica/technology-lab"),
    ("MIT Tech Review", "海外", "https://www.technologyreview.com/feed/"),
    ("VentureBeat AI", "海外", "https://venturebeat.com/category/ai/feed/"),
    ("Hacker News AI", "海外", "https://hnrss.org/frontpage?points=100"),
    ("Import AI", "海外", "https://importai.substack.com/feed"),
    ("The Batch", "海外", "https://www.deeplearning.ai/the-batch/feed/"),
]

AI_KEYWORD_RE = re.compile(
    r"(ai|aigc|llm|gpt|claude|gemini|deepseek|qwen|通义|千问|豆包|kimi|月之暗面|智谱|glm|minimax|"
    r"文心|混元|llama|mistral|grok|openai|anthropic|deepmind|nvidia|英伟达|cuda|gpu|算力|芯片|"
    r"大模型|模型|智能体|agent|mcp|rag|微调|推理|多模态|视频生成|sora|veo|kling|可灵|即梦|"
    r"机器人|具身智能|自动驾驶|开源|hugging\s*face|cursor|copilot|codex|编程|人工智能|机器学习|"
    r"transformer|neural|diffusion|benchmark|api|token)",
    re.IGNORECASE,
)

MAX_STORED_EPISODES = 60


def clean_html(raw: str) -> str:
    if not raw:
        return ""
    text = html.unescape(raw)
    text = re.sub(r"<script[\s\S]*?</script>", " ", text, flags=re.IGNORECASE)
    text = re.sub(r"<style[\s\S]*?</style>", " ", text, flags=re.IGNORECASE)
    text = re.sub(r"<[^>]+>", " ", text)
    text = re.sub(r"https?://\S+", "", text)
    text = re.sub(r"\s+", " ", text).strip()
    return text


def parse_entry_timestamp(entry: Any) -> float:
    for key in ("published_parsed", "updated_parsed"):
        st = getattr(entry, key, None) or (entry.get(key) if isinstance(entry, dict) else None)
        if st:
            try:
                return time.mktime(st) - time.timezone
            except Exception:
                pass
    for key in ("published", "updated"):
        raw = getattr(entry, key, None) or (entry.get(key) if isinstance(entry, dict) else None)
        if raw:
            try:
                dt = email.utils.parsedate_to_datetime(str(raw))
                if dt.tzinfo is None:
                    dt = dt.replace(tzinfo=timezone.utc)
                return dt.timestamp()
            except Exception:
                pass
    return 0.0


def fetch_single_feed(source_name: str, region: str, url: str, cutoff_ts: float) -> List[Dict[str, Any]]:
    headers = {
        "User-Agent": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 MKMusic-AIDaily/1.0",
        "Accept": "application/rss+xml, application/atom+xml, application/xml, text/xml, */*",
    }
    try:
        resp = requests.get(url, headers=headers, timeout=12)
        if resp.status_code != 200 or not resp.content:
            return []
        parsed = feedparser.parse(resp.content)
        out: List[Dict[str, Any]] = []
        for entry in (parsed.entries or [])[:15]:
            title = clean_html(str(entry.get("title", "")))
            if not title or len(title) < 4:
                continue
            summary = clean_html(str(entry.get("summary", "") or entry.get("description", "")))
            if len(summary) > 420:
                summary = summary[:420].rstrip() + "..."
            ts = parse_entry_timestamp(entry)
            # Keep items from the recent window (or top 3 if feed lacks timestamps)
            if ts > 0 and ts < cutoff_ts:
                continue
            # Filter broad general tech feeds to AI/LLM/frontier tech
            if source_name in ("36氪", "少数派", "虎嗅", "爱范儿", "Hacker News AI", "GitHub Blog", "InfoQ中文"):
                if not AI_KEYWORD_RE.search(f"{title} {summary}"):
                    continue
            out.append(
                {
                    "source": source_name,
                    "region": region,
                    "title": title,
                    "summary": summary,
                    "link": str(entry.get("link", "")),
                    "ts": ts,
                }
            )
            if len(out) >= 5:
                break
        return out
    except Exception as exc:
        print(f"[feed] skip {source_name}: {exc}")
        return []


def collect_recent_ai_news(now_bj: datetime) -> List[Dict[str, Any]]:
    # Primary window: past 40 hours (covers timezone differences cleanly)
    cutoff_ts = (now_bj - timedelta(hours=40)).timestamp()
    all_items: List[Dict[str, Any]] = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
        futs = [pool.submit(fetch_single_feed, n, r, u, cutoff_ts) for n, r, u in AI_RSS_FEEDS]
        for fut in concurrent.futures.as_completed(futs):
            all_items.extend(fut.result())

    # If weekend/holiday is unusually quiet (<12 items), expand window to 96h
    if len(all_items) < 12:
        print(f"[feed] only {len(all_items)} items in 40h, expanding to 96h...")
        cutoff_96 = (now_bj - timedelta(hours=96)).timestamp()
        all_items.clear()
        with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
            futs = [pool.submit(fetch_single_feed, n, r, u, cutoff_96) for n, r, u in AI_RSS_FEEDS]
            for fut in concurrent.futures.as_completed(futs):
                all_items.extend(fut.result())

    # Deduplicate by normalized title and balance domestic + global
    seen = set()
    domestic: List[Dict[str, Any]] = []
    global_items: List[Dict[str, Any]] = []
    all_items.sort(key=lambda x: x["ts"], reverse=True)
    for item in all_items:
        key = re.sub(r"[\W_]+", "", item["title"].lower())[:28]
        if not key or key in seen:
            continue
        seen.add(key)
        if item["region"] == "国内":
            domestic.append(item)
        else:
            global_items.append(item)

    selected = domestic[:18] + global_items[:20]
    print(f"[feed] collected {len(selected)} news items (domestic={min(len(domestic),18)}, global={min(len(global_items),20)})")
    return selected


def call_gemini_script(news_items: List[Dict[str, Any]], now_bj: datetime, api_key: str) -> Dict[str, Any]:
    date_label = f"{now_bj.year}年{now_bj.month}月{now_bj.day}日 {WEEKDAY_CN[now_bj.weekday()]}"
    news_lines = []
    for idx, it in enumerate(news_items, 1):
        news_lines.append(f"{idx}. [{it['region']}·{it['source']}] {it['title']}\n   摘要：{it['summary']}")
    news_block = "\n".join(news_lines)

    prompt = f"""你是王牌中文科技播客《MK 每日 AI 科技早报》的总编剧。今天是北京时间 {date_label}。
请你根据下面今天实时采集的国内外 AI 与大模型一手资讯，创作一期**内容扎实、观点犀利、自然松弛的男女双主播深度对谈播客脚本**。

### 主播设定
- **林澈（男主播）**：沉稳有洞察的 AI 架构师/科技观察者，擅长讲清技术原理、模型演进脉络、算力与产业逻辑，能用生活化类比让复杂技术一听就懂。
- **苏晚（女主播）**：敏锐灵动的 AI 产品编辑，擅长提问追问、捕捉产品亮点、关注普通用户和开发者真实能怎么用、偶尔带点克制幽默。

### 节目结构与长度要求（目标音频时长 7~10 分钟，总字数严格控制在 2400~3100 汉字，对话轮次 42~62 轮）
1. **自然开场（3~4 轮）**：亲切问候听众，报出「{date_label}」和节目名《MK 每日 AI 科技早报》，用两三句话预告今天最值得关注的核心看点。
2. **深度头条精讲（3~4 条，占全文约 65% 篇幅）**：
   - 从素材中精选最重磅的 **3~4 条** 国内外 AI/大模型新闻（尽量兼顾国内和海外动态）；
   - 每条新闻不要只念标题，而是像真人聊天一样展开 **8~12 轮深度对谈**：发生了什么 → 背后的技术/产品突破点 → 对大模型竞争格局或生态的影响 → 对普通用户/开发者的实际意义。
3. **前沿快讯速递（4~5 条，占全文约 25% 篇幅）**：
   - 两人交替播报并简短点评 4~5 条值得关注的开源项目、AI 工具更新、硬件/算力或行业融资动态。
4. **温暖收尾（2~3 轮）**：一句简短的今日观察总结，祝听众今天工作学习顺利，明天早间继续在 MK音乐 相见。

### 严苛写作规范
- **绝对忠实于提供的今日素材**，禁止编造素材里没有的具体参数、版本号或发布事件；英文专有名词（如 OpenAI、Claude、Gemini、DeepSeek、Agent、MCP 等）自然保留英文拼写，其余全部用流畅地道的中文口语表达。
- **极致口语化与自然互动**：避免书面腔、避免“第一、第二、第三”的机械列举；多用“说到这个”“确实”“有意思的是”“你刚才提到这一点很关键”等自然承接，每轮发言控制在 30~95 字之间，节奏错落有致。
- **绝对不要输出**任何舞台动作括号（如“（笑）”、“[音效]”）、Markdown 星号 `**`、井号 `#` 或网址链接，因为每一句都会直接交给语音合成引擎朗读。

### 严格 JSON 输出格式（仅返回纯 JSON，不要代码块标记以外的多余说明）
{{
  "episode_title": "18~30字的精彩中文单集标题（概括今天最抓眼球的 2 个焦点，不要带日期前缀）",
  "summary": "60~100字的单集精彩简介，用于播客列表与单集详情展示",
  "topics": ["关键词1", "关键词2", "关键词3"],
  "dialogue": [
    {{"speaker": "苏晚", "text": "早上好各位听众，欢迎收听今天的 MK 每日 AI 科技早报……"}},
    {{"speaker": "林澈", "text": "……"}}
  ]
}}

### 今日实时采集的国内外 AI 科技资讯素材
{news_block}
"""

    custom_model = os.environ.get("GEMINI_MODEL", "").strip()
    models_to_try = ([custom_model] if custom_model else []) + [
        m for m in GEMINI_MODEL_CHAIN if m != custom_model
    ]

    last_err = None
    for model_id in models_to_try:
        endpoint = f"https://generativelanguage.googleapis.com/v1beta/models/{model_id}:generateContent?key={api_key}"
        payload = {
            "contents": [{"role": "user", "parts": [{"text": prompt}]}],
            "generationConfig": {
                "temperature": 0.72,
                "maxOutputTokens": 16384,
                "responseMimeType": "application/json",
                "thinkingConfig": {"thinkingBudget": 1024},
            },
        }
        for attempt in range(2):
            try:
                print(f"[llm] calling {model_id} (attempt {attempt + 1})...", flush=True)
                resp = requests.post(endpoint, json=payload, timeout=150)
                if resp.status_code == 400 and "thinkingConfig" in resp.text:
                    # Model does not support thinkingConfig; retry cleanly without it
                    payload["generationConfig"].pop("thinkingConfig", None)
                    resp = requests.post(endpoint, json=payload, timeout=150)
                if resp.status_code in (429, 503):
                    last_err = f"{model_id} HTTP {resp.status_code}: {resp.text[:220]}"
                    print(f"[llm] transient {resp.status_code} -> {last_err}", flush=True)
                    if attempt == 0:
                        time.sleep(5)
                        continue
                    break
                if resp.status_code != 200:
                    last_err = f"{model_id} HTTP {resp.status_code}: {resp.text[:260]}"
                    print(f"[llm] fallback -> {last_err}", flush=True)
                    break
                body = resp.json()
                cand = (body.get("candidates") or [{}])[0]
                finish_reason = cand.get("finishReason", "")
                parts = cand.get("content", {}).get("parts") or []
                raw_text = "".join(p.get("text", "") for p in parts if not p.get("thought")).strip()
                if not raw_text:
                    raw_text = "".join(p.get("text", "") for p in parts).strip()
                raw_text = re.sub(r"^```(?:json)?\s*", "", raw_text)
                raw_text = re.sub(r"\s*```$", "", raw_text)
                if not raw_text:
                    last_err = f"{model_id} empty text (finishReason={finish_reason})"
                    print(f"[llm] fallback -> {last_err}", flush=True)
                    break
                data = json.loads(raw_text)
                dialogue = data.get("dialogue") or []
                if len(dialogue) < 12:
                    last_err = f"{model_id} returned too few turns ({len(dialogue)})"
                    print(f"[llm] fallback -> {last_err}", flush=True)
                    break
                total_chars = sum(len(str(t.get("text", ""))) for t in dialogue)
                print(
                    f"[llm] success via {model_id} (finish={finish_reason}): "
                    f"{len(dialogue)} turns, {total_chars} chars, title={data.get('episode_title')}",
                    flush=True,
                )
                data["_model"] = model_id
                return data
            except Exception as exc:
                last_err = f"{model_id} exception: {exc}"
                print(f"[llm] fallback -> {last_err}", flush=True)
                break

    raise RuntimeError(f"All Gemini models failed: {last_err}")


def sanitize_spoken_text(text: str) -> str:
    s = str(text or "")
    s = re.sub(r"[\(（\[【][^\)）\]】]{0,16}[\)）\]】]", "", s)  # strip stage directions like (笑)
    s = re.sub(r"[*_`#>~]", "", s)
    s = re.sub(r"https?://\S+", "", s)
    s = re.sub(r"\s+", " ", s).strip()
    return s


async def synth_turn(idx: int, speaker: str, text: str, out_path: Path, sem: asyncio.Semaphore) -> Tuple[int, str, str, Path]:
    cfg = HOST_VOICES.get(speaker, HOST_VOICES["林澈"])
    clean = sanitize_spoken_text(text)
    if not clean:
        raise ValueError(f"Empty turn {idx}")
    async with sem:
        for attempt in range(4):
            try:
                comm = edge_tts.Communicate(
                    text=clean,
                    voice=cfg["voice"],
                    rate=cfg["rate"],
                    pitch=cfg["pitch"],
                )
                await comm.save(str(out_path))
                if out_path.exists() and out_path.stat().st_size > 800:
                    return idx, speaker, clean, out_path
            except Exception as exc:
                print(f"[tts] turn {idx} attempt {attempt + 1} failed: {exc}")
                await asyncio.sleep(1.2 * (attempt + 1))
    raise RuntimeError(f"TTS failed permanently on turn {idx}")


def get_audio_duration_sec(path: Path) -> float:
    try:
        return float(MP3(str(path)).info.length)
    except Exception:
        out = subprocess.check_output(
            [
                "ffprobe",
                "-v",
                "error",
                "-show_entries",
                "format=duration",
                "-of",
                "default=noprint_wrappers=1:nokey=1",
                str(path),
            ],
            text=True,
        )
        return float(out.strip())


def make_silence_mp3(duration_sec: float, out_path: Path) -> None:
    subprocess.run(
        [
            "ffmpeg",
            "-y",
            "-loglevel",
            "error",
            "-f",
            "lavfi",
            "-i",
            "anullsrc=r=44100:cl=stereo",
            "-t",
            f"{duration_sec:.3f}",
            "-c:a",
            "libmp3lame",
            "-b:a",
            "128k",
            str(out_path),
        ],
        check=True,
    )


def make_soft_chime_mp3(out_path: Path, is_outro: bool = False) -> None:
    # Subtle, warm minimalist studio triad chord (C5-E5-G5 soft swell, zero harshness)
    dur = 2.6 if not is_outro else 3.0
    expr = (
        "0.09*sin(2*PI*523.25*t)*exp(-1.1*t)"
        "+0.07*sin(2*PI*659.25*t)*exp(-0.9*t)"
        "+0.06*sin(2*PI*783.99*t)*exp(-0.75*t)"
        "+0.04*sin(2*PI*1046.5*t)*exp(-1.3*t)"
    )
    fade_out = f"afade=t=in:st=0:d=0.35,afade=t=out:st={dur - 1.1:.2f}:d=1.1,lowpass=f=2800"
    subprocess.run(
        [
            "ffmpeg",
            "-y",
            "-loglevel",
            "error",
            "-f",
            "lavfi",
            "-i",
            f"aevalsrc={expr}:s=44100:d={dur}",
            "-af",
            f"{fade_out},aformat=channel_layouts=stereo",
            "-c:a",
            "libmp3lame",
            "-b:a",
            "128k",
            str(out_path),
        ],
        check=True,
    )


def normalize_turn_to_wav(src: Path, dst: Path) -> None:
    subprocess.run(
        [
            "ffmpeg",
            "-y",
            "-loglevel",
            "error",
            "-i",
            str(src),
            "-ar",
            "44100",
            "-ac",
            "2",
            "-c:a",
            "pcm_s16le",
            str(dst),
        ],
        check=True,
    )


def format_lrc_ts(sec: float) -> str:
    ms_total = max(0, int(round(sec * 1000)))
    m = ms_total // 60000
    s = (ms_total % 60000) // 1000
    cs = (ms_total % 1000) // 10
    return f"[{m:02d}:{s:02d}.{cs:02d}]"


async def synthesize_episode_audio(
    dialogue: List[Dict[str, str]],
    out_mp3: Path,
    out_lrc: Path,
) -> Tuple[int, int]:
    """Synthesizes all dialogue turns, stitches with intro/outro & pacing, returns (duration_sec, bytes)."""
    with tempfile.TemporaryDirectory(prefix="mk_ai_pod_") as tmp:
        tmp_dir = Path(tmp)
        sem = asyncio.Semaphore(5)

        valid_turns = []
        for idx, item in enumerate(dialogue):
            sp = str(item.get("speaker", "林澈")).strip()
            if sp not in HOST_VOICES:
                sp = "苏晚" if idx % 2 == 0 else "林澈"
            txt = sanitize_spoken_text(item.get("text", ""))
            if txt:
                valid_turns.append((len(valid_turns), sp, txt))

        print(f"[tts] synthesizing {len(valid_turns)} turns via edge-tts...")
        tasks = [
            synth_turn(i, sp, txt, tmp_dir / f"raw_{i:03d}.mp3", sem)
            for i, sp, txt in valid_turns
        ]
        synthesized = await asyncio.gather(*tasks)
        synthesized.sort(key=lambda x: x[0])

        # Build intro chime, short/medium silences, outro chime
        intro_mp3 = tmp_dir / "intro.mp3"
        outro_mp3 = tmp_dir / "outro.mp3"
        gap_turn_mp3 = tmp_dir / "gap_turn.mp3"
        gap_same_mp3 = tmp_dir / "gap_same.mp3"
        make_soft_chime_mp3(intro_mp3, is_outro=False)
        make_soft_chime_mp3(outro_mp3, is_outro=True)
        make_silence_mp3(0.26, gap_turn_mp3)
        make_silence_mp3(0.16, gap_same_mp3)

        # Normalize everything into 44.1kHz stereo WAV so concat is 100% glitch-free
        intro_wav = tmp_dir / "intro.wav"
        outro_wav = tmp_dir / "outro.wav"
        gap_turn_wav = tmp_dir / "gap_turn.wav"
        gap_same_wav = tmp_dir / "gap_same.wav"
        normalize_turn_to_wav(intro_mp3, intro_wav)
        normalize_turn_to_wav(outro_mp3, outro_wav)
        normalize_turn_to_wav(gap_turn_mp3, gap_turn_wav)
        normalize_turn_to_wav(gap_same_mp3, gap_same_wav)

        concat_entries: List[Path] = [intro_wav]
        lrc_lines: List[str] = ["[00:00.00]MK 每日 AI 科技早报 · 林澈 & 苏晚"]
        cursor_sec = get_audio_duration_sec(intro_mp3)

        prev_speaker = None
        for idx, speaker, text, raw_mp3 in synthesized:
            if prev_speaker is not None:
                if prev_speaker != speaker:
                    concat_entries.append(gap_turn_wav)
                    cursor_sec += 0.26
                else:
                    concat_entries.append(gap_same_wav)
                    cursor_sec += 0.16
            lrc_lines.append(f"{format_lrc_ts(cursor_sec)}{speaker}：{text}")
            turn_wav = tmp_dir / f"turn_{idx:03d}.wav"
            normalize_turn_to_wav(raw_mp3, turn_wav)
            concat_entries.append(turn_wav)
            cursor_sec += get_audio_duration_sec(raw_mp3)
            prev_speaker = speaker

        concat_entries.append(gap_turn_wav)
        concat_entries.append(outro_wav)

        concat_list = tmp_dir / "concat.txt"
        concat_list.write_text(
            "\n".join(f"file '{p.as_posix()}'" for p in concat_entries),
            encoding="utf-8",
        )

        # Single-pass broadcast loudness normalization -> 96kbps stereo MP3 (crisp voice, ~6-8 MB for 9 min)
        subprocess.run(
            [
                "ffmpeg",
                "-y",
                "-loglevel",
                "error",
                "-f",
                "concat",
                "-safe",
                "0",
                "-i",
                str(concat_list),
                "-af",
                "loudnorm=I=-16:TP=-1.5:LRA=11",
                "-c:a",
                "libmp3lame",
                "-b:a",
                "96k",
                "-ar",
                "44100",
                str(out_mp3),
            ],
            check=True,
        )

        out_lrc.write_text("\n".join(lrc_lines) + "\n", encoding="utf-8")
        dur_sec = int(round(get_audio_duration_sec(out_mp3)))
        size_bytes = out_mp3.stat().st_size
        print(f"[audio] rendered {out_mp3.name}: {dur_sec // 60}m{dur_sec % 60:02d}s ({size_bytes / 1024 / 1024:.2f} MB)")
        return dur_sec, size_bytes


def format_itunes_duration(sec: int) -> str:
    m, s = divmod(max(0, sec), 60)
    h, m = divmod(m, 60)
    return f"{h:02d}:{m:02d}:{s:02d}" if h > 0 else f"{m:02d}:{s:02d}"


def build_rss_feed(episodes: List[Dict[str, Any]], public_base: str) -> str:
    cover_url = f"{public_base}/cover.jpg"
    now_rfc = email.utils.format_datetime(datetime.now(BEIJING_TZ))
    items_xml: List[str] = []
    for ep in episodes:
        title = xml_escape(ep["title"])
        desc = xml_escape(ep.get("summary", ""))
        audio_url = xml_escape(ep["audioUrl"])
        guid = xml_escape(ep["id"])
        pub_rfc = xml_escape(ep["pubDateRfc"])
        size_bytes = int(ep.get("sizeBytes", 0))
        dur_str = format_itunes_duration(int(ep.get("durationSec", 0)))
        items_xml.append(
            f"""    <item>
      <title>{title}</title>
      <description><![CDATA[{ep.get("summary", "")}]]></description>
      <guid isPermaLink="false">{guid}</guid>
      <pubDate>{pub_rfc}</pubDate>
      <enclosure url="{audio_url}" length="{size_bytes}" type="audio/mpeg" />
      <itunes:duration>{dur_str}</itunes:duration>
      <itunes:image href="{xml_escape(cover_url)}" />
      <itunes:explicit>false</itunes:explicit>
    </item>"""
        )

    return f"""<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" xmlns:atom="http://www.w3.org/2005/Atom">
  <channel>
    <title>MK 每日 AI 科技早报</title>
    <link>{xml_escape(public_base)}/feed.xml</link>
    <language>zh-CN</language>
    <description>MK音乐专属 · 男女双主播每日深度对谈，精选过去 24 小时国内外 AI 大模型、开源生态与前沿科技要闻</description>
    <lastBuildDate>{xml_escape(now_rfc)}</lastBuildDate>
    <itunes:author>林澈 &amp; 苏晚 · MK音乐</itunes:author>
    <itunes:subtitle>每日国内外 AI 大模型与前沿科技双主播深度播报</itunes:subtitle>
    <itunes:category text="Technology" />
    <itunes:explicit>false</itunes:explicit>
    <itunes:image href="{xml_escape(cover_url)}" />
    <image>
      <url>{xml_escape(cover_url)}</url>
      <title>MK 每日 AI 科技早报</title>
      <link>{xml_escape(public_base)}/feed.xml</link>
    </image>
{chr(10).join(items_xml)}
  </channel>
</rss>
"""


def supabase_upload(
    supabase_url: str,
    service_key: str,
    bucket: str,
    object_path: str,
    data: bytes,
    content_type: str,
    cache_control: str = "3600",
) -> str:
    url = f"{supabase_url.rstrip('/')}/storage/v1/object/{bucket}/{object_path}"
    headers = {
        "Authorization": f"Bearer {service_key}",
        "apikey": service_key,
        "Content-Type": content_type,
        "x-upsert": "true",
        "cache-control": cache_control,
    }
    resp = requests.post(url, headers=headers, data=data, timeout=120)
    if resp.status_code not in (200, 201):
        raise RuntimeError(f"Supabase upload {object_path} failed ({resp.status_code}): {resp.text[:300]}")
    return f"{supabase_url.rstrip('/')}/storage/v1/object/public/{bucket}/{object_path}"


def supabase_delete(supabase_url: str, service_key: str, bucket: str, object_paths: List[str]) -> None:
    if not object_paths:
        return
    url = f"{supabase_url.rstrip('/')}/storage/v1/object/{bucket}"
    headers = {
        "Authorization": f"Bearer {service_key}",
        "apikey": service_key,
        "Content-Type": "application/json",
    }
    try:
        requests.delete(url, headers=headers, json={"prefixes": object_paths}, timeout=30)
    except Exception as exc:
        print(f"[supabase] cleanup warning: {exc}")


def fetch_existing_manifest(public_base: str) -> List[Dict[str, Any]]:
    try:
        resp = requests.get(f"{public_base}/episodes.json?t={int(time.time())}", timeout=15)
        if resp.status_code == 200:
            data = resp.json()
            if isinstance(data, list):
                return data
    except Exception:
        pass
    return []


async def main() -> None:
    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not api_key:
        raise RuntimeError("Missing GEMINI_API_KEY environment variable")

    supabase_url = os.environ.get("SUPABASE_URL", "https://xixmetnnxdayxbfyncyk.supabase.co").strip().rstrip("/")
    supabase_service_key = os.environ.get("SUPABASE_SERVICE_ROLE_KEY", "").strip()
    bucket = os.environ.get("SUPABASE_PODCAST_BUCKET", "ai-daily-podcast").strip()
    dry_run = os.environ.get("DRY_RUN", "").lower() in ("1", "true", "yes")

    now_bj = datetime.now(BEIJING_TZ)
    date_slug = now_bj.strftime("%Y-%m-%d")
    date_prefix = f"{now_bj.month}月{now_bj.day}日"

    out_dir = Path(os.environ.get("OUTPUT_DIR", "out_podcast"))
    out_dir.mkdir(parents=True, exist_ok=True)

    # 1. Gather today's domestic & international AI news
    news_items = collect_recent_ai_news(now_bj)
    if not news_items:
        raise RuntimeError("No AI news items fetched from RSS feeds")

    # 2. Generate deep dual-host Chinese podcast script via latest Gemini
    script = call_gemini_script(news_items, now_bj, api_key)
    raw_title = str(script.get("episode_title") or "国内外大模型与 AI 前沿早报").strip()
    ep_title = f"{date_prefix} · {raw_title}"
    summary = str(script.get("summary") or "林澈与苏晚每日双主播深度对谈国内外 AI 大模型动态。").strip()
    dialogue = script["dialogue"]

    # 3. Synthesize broadcast MP3 + synced LRC
    mp3_name = f"mk-ai-{date_slug}.mp3"
    lrc_name = f"mk-ai-{date_slug}.lrc"
    out_mp3 = out_dir / mp3_name
    out_lrc = out_dir / lrc_name
    (out_dir / f"mk-ai-{date_slug}.json").write_text(
        json.dumps(script, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )

    dur_sec, size_bytes = await synthesize_episode_audio(dialogue, out_mp3, out_lrc)

    if dry_run or not supabase_service_key:
        print(f"[done] local build complete at {out_mp3} (upload skipped: dry_run={dry_run}, has_supabase_key={bool(supabase_service_key)})")
        return

    # 4. Upload cover, MP3, LRC, rolling episodes.json & RSS feed.xml to Supabase Storage
    public_base = f"{supabase_url}/storage/v1/object/public/{bucket}"
    script_dir = Path(__file__).resolve().parent
    cover_local = script_dir / "cover.jpg"
    if cover_local.exists():
        supabase_upload(supabase_url, supabase_service_key, bucket, "cover.jpg", cover_local.read_bytes(), "image/jpeg", "86400")

    mp3_obj = f"episodes/{mp3_name}"
    lrc_obj = f"episodes/{lrc_name}"
    audio_url = supabase_upload(supabase_url, supabase_service_key, bucket, mp3_obj, out_mp3.read_bytes(), "audio/mpeg", "604800")
    lrc_url = supabase_upload(supabase_url, supabase_service_key, bucket, lrc_obj, out_lrc.read_bytes(), "text/plain; charset=utf-8", "604800")

    existing = fetch_existing_manifest(public_base)
    ep_id = f"mk_ai_daily_{date_slug}"
    new_entry = {
        "id": ep_id,
        "date": date_slug,
        "title": ep_title,
        "summary": summary,
        "audioUrl": audio_url,
        "lrcUrl": lrc_url,
        "mp3Path": mp3_obj,
        "lrcPath": lrc_obj,
        "durationSec": dur_sec,
        "sizeBytes": size_bytes,
        "pubDateRfc": email.utils.format_datetime(now_bj),
        "model": script.get("_model", ""),
    }

    # Replace same-day entry if re-run, keep newest MAX_STORED_EPISODES
    merged = [new_entry] + [e for e in existing if e.get("id") != ep_id]
    kept = merged[:MAX_STORED_EPISODES]
    evicted = merged[MAX_STORED_EPISODES:]

    if evicted:
        to_del = []
        for old in evicted:
            if old.get("mp3Path"):
                to_del.append(old["mp3Path"])
            if old.get("lrcPath"):
                to_del.append(old["lrcPath"])
        supabase_delete(supabase_url, supabase_service_key, bucket, to_del)

    feed_xml = build_rss_feed(kept, public_base)
    (out_dir / "feed.xml").write_text(feed_xml, encoding="utf-8")

    supabase_upload(
        supabase_url,
        supabase_service_key,
        bucket,
        "episodes.json",
        json.dumps(kept, ensure_ascii=False, indent=2).encode("utf-8"),
        "application/json; charset=utf-8",
        "300",
    )
    feed_url = supabase_upload(
        supabase_url,
        supabase_service_key,
        bucket,
        "feed.xml",
        feed_xml.encode("utf-8"),
        "application/rss+xml; charset=utf-8",
        "300",
    )
    print(f"[published] RSS feed live at: {feed_url}")
    print(f"[published] Today's episode: {ep_title} -> {audio_url}")


if __name__ == "__main__":
    asyncio.run(main())
