#!/usr/bin/env python3
"""
MK 每日 AI 科技早报 · Solo Female Broadcast-Grade Daily AI & LLM Podcast Generator

Upgraded v2 Pipeline:
1. Concurrently fetches 25+ domestic & global AI / LLM / Tech RSS feeds (past 40h window).
2. Prompts the latest Gemini frontier model (gemini-3.8-flash -> gemini-3.7-flash -> fallback chain)
   to craft a rich, warm, insightful solo female broadcast script (configurable TARGET_MINUTES,
   default 11 minutes / ~3300-4000 Chinese chars) organized into natural spoken sections.
3. Synthesizes ultra-natural human-like female voice via Google's native Gemini 3.8 TTS engine
   (gemini-3.8-flash-tts -> gemini-3.8-flash-lite-tts -> gemini-2.5-flash-preview-tts, voice Aoede)
   with automatic Edge-TTS (zh-CN-XiaoyiNeural) fallback for 100% reliability.
4. Generates a warm, royalty-free morning-coffee lo-fi Rhodes electric piano + soft ambient pad BGM bed,
   mixes it cleanly beneath the voice with automatic broadcast sidechain ducking (warm intro swell ->
   gentle low bed behind speech -> breathing swells at section pauses -> smooth outro fade),
   applies EBU R128 loudness normalization, and builds a sentence-level synced .lrc transcript.
5. Publishes MP3, LRC, cover.jpg, episodes.json, and RSS 2.0 feed.xml to Supabase Storage
   (direct proxy-free playback in mainland China), rolling the newest 60 episodes.
"""

import array
import asyncio
import base64
import concurrent.futures
import email.utils
import html
import json
import math
import os
import re
import subprocess
import tempfile
import time
import wave
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple
from xml.sax.saxutils import escape as xml_escape

import edge_tts
import feedparser
import requests
from mutagen.mp3 import MP3

from bgm_generator import generate_lofi_bgm_loop, generate_transition_chime

BEIJING_TZ = timezone(timedelta(hours=8))
WEEKDAY_CN = ["星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"]

HOST_NAME = "诗晴"
GEMINI_TTS_VOICE = os.environ.get("GEMINI_TTS_VOICE", "Aoede").strip() or "Aoede"
EDGE_FALLBACK_VOICE = "zh-CN-XiaoyiNeural"
AUDIO_EXTS = {".mp3", ".wav", ".m4a", ".flac", ".ogg"}

GEMINI_SCRIPT_MODELS = [
    "gemini-3.8-flash",
    "gemini-3.7-flash",
    "gemini-3.6-flash",
    "gemini-3.5-flash",
    "gemini-4-hydrogen",
    "gemini-3.5-flash-lite",
    "gemini-flash-latest",
]

GEMINI_TTS_MODELS = [
    "gemini-3.8-flash-tts",
    "gemini-3.1-flash-tts-preview",
    "gemini-2.5-flash-preview-tts",
    "gemini-3.8-flash-lite-tts",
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
        "User-Agent": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 MKMusic-AIDaily/2.0",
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
            if len(summary) > 460:
                summary = summary[:460].rstrip() + "..."
            ts = parse_entry_timestamp(entry)
            if ts > 0 and ts < cutoff_ts:
                continue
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
        print(f"[feed] skip {source_name}: {exc}", flush=True)
        return []


def collect_recent_ai_news(now_bj: datetime) -> List[Dict[str, Any]]:
    cutoff_ts = (now_bj - timedelta(hours=40)).timestamp()
    all_items: List[Dict[str, Any]] = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
        futs = [pool.submit(fetch_single_feed, n, r, u, cutoff_ts) for n, r, u in AI_RSS_FEEDS]
        for fut in concurrent.futures.as_completed(futs):
            all_items.extend(fut.result())

    if len(all_items) < 12:
        print(f"[feed] only {len(all_items)} items in 40h, expanding to 96h...", flush=True)
        cutoff_96 = (now_bj - timedelta(hours=96)).timestamp()
        all_items.clear()
        with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
            futs = [pool.submit(fetch_single_feed, n, r, u, cutoff_96) for n, r, u in AI_RSS_FEEDS]
            for fut in concurrent.futures.as_completed(futs):
                all_items.extend(fut.result())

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

    selected = domestic[:18] + global_items[:22]
    print(f"[feed] collected {len(selected)} news items (domestic={min(len(domestic),18)}, global={min(len(global_items),22)})", flush=True)
    return selected


def call_gemini_solo_script(
    news_items: List[Dict[str, Any]],
    now_bj: datetime,
    api_key: str,
    target_minutes_spec: str,
) -> Dict[str, Any]:
    date_label = f"{now_bj.year}年{now_bj.month}月{now_bj.day}日 {WEEKDAY_CN[now_bj.weekday()]}"
    spec = (target_minutes_spec or "auto").strip().lower()
    if spec in ("", "auto", "dynamic"):
        # Dynamically size episode between 10 and 20 minutes based on today's news richness
        n_count = len(news_items)
        if n_count >= 32:
            min_chars, max_chars = 3800, 5600
            headline_desc = "5~6 条重磅深度头条（如今天大事件极多可写 6 条，常规写 5 条）"
            brief_desc = "6~7 条前沿短讯"
            duration_guide = "10~20 分钟动态自适应（今天资讯量非常充足，全文请务必达到 3800~5600 汉字，自然落在 13~18 分钟，把每条头条讲深讲透，不注水也不仓促）"
        elif n_count >= 20:
            min_chars, max_chars = 3300, 4600
            headline_desc = "4~5 条重磅深度头条"
            brief_desc = "5~6 条前沿短讯"
            duration_guide = "10~20 分钟动态自适应（今天资讯量适中，全文请达到 3300~4600 汉字，自然落在 11~15 分钟）"
        else:
            min_chars, max_chars = 3000, 3900
            headline_desc = "4 条重磅深度头条"
            brief_desc = "4~5 条前沿短讯"
            duration_guide = "10~20 分钟动态自适应（今天资讯偏精炼，全文控制在 3000~3900 汉字，自然落在 10~13 分钟，绝不凑字数）"
    else:
        try:
            target_m = max(5, min(25, int(spec)))
        except ValueError:
            target_m = 14
        min_chars = max(1400, int(target_m * 255))
        max_chars = max(min_chars + 600, int(target_m * 305))
        h_cnt = 5 if target_m >= 13 else (4 if target_m >= 9 else 3)
        b_cnt = 6 if target_m >= 13 else (5 if target_m >= 9 else 4)
        headline_desc = f"{h_cnt} 条重磅深度头条"
        brief_desc = f"{b_cnt} 条前沿短讯"
        duration_guide = f"约 {target_m} 分钟（全文总字数控制在 {min_chars}~{max_chars} 汉字）"

    news_lines = []
    for idx, it in enumerate(news_items, 1):
        news_lines.append(f"{idx}. [{it['region']}·{it['source']}] {it['title']}\n   摘要：{it['summary']}")
    news_block = "\n".join(news_lines)

    prompt = f"""你是中文旗舰科技早报播客《MK 每日 AI 科技早报》的金牌女主播「{HOST_NAME}」。今天是北京时间 {date_label}。
请参考《声动早咖啡》《AI日报头条》这类顶级中文科技早报的质感，根据今天实时采集的国内外 AI 与大模型一手资讯，创作一期**单人女声深度播报脚本**。

### 主播风格与气质
- **温润松弛、有洞察力、像朋友在清晨喝着咖啡跟你聊天**——绝不要像新闻联播那样死板背稿，也不要过度浮夸喊麦。
- 善用自然口语过渡（如“说起来很有意思”“如果你平时也在用这类工具”“把镜头拉回国内”“聊完这几条重磅头条，咱们再快速扫一眼今天的几条行业快讯”），把复杂的大模型参数、架构、产品变化讲成一听就懂的清晰脉络和真实价值。
- **严禁在播报中间重复自我介绍！** 只有在第 1 个开场 segment 说一次“欢迎收听 MK 每日 AI 科技早报，我是{HOST_NAME}”，在中间的任何头条、快讯段落中，绝对不要再说“我是{HOST_NAME}”“欢迎收听”“下面由我为您播报”等重复开场白，直接自然衔接新闻内容。

### 节目结构与长度要求（目标时长：{duration_guide}；严格按“每个话题 1 个 segment”组织，程序会在每个 segment 之间插入新闻转场提示音效）
1. **第 1 个 segment · 温暖开场（约 180~240 字）**：亲切向听众问早安，报出「{date_label}」与《MK 每日 AI 科技早报》，介绍自己叫「{HOST_NAME}」，顺口点出今天最精彩的 2~3 个焦点悬念。
2. **中间若干 segment · 深度头条精讲（共 {headline_desc}，每条新闻严格独立占 1 个 segment，每条约 500~680 字）**：
   - 精选今天最具影响力的国内外 AI/大模型/具身智能/算力大事件（必须兼顾国内与海外动态）；
   - 每条讲透四个层次：具体发生了什么 → 核心技术/产品亮点在哪里 → 背后的竞争格局与行业信号 → 对普通用户或开发者意味着什么。
3. **倒数第 2 个 segment · 前沿快讯速递（共 {brief_desc}，合并在 1 个流畅播报 segment 内，约 600~850 字）**：
   - 串烧播报开源社区、AI 编程工具、多模态模型、投融资与大厂动向，每条都给出一句画龙点睛的观察。
4. **最后 1 个 segment · 今日小结与温暖收尾（约 160~230 字）**：用一两句话串联今天科技圈的共同趋势，祝听众新的一天高效顺心，明天早间继续在 MK音乐 与{HOST_NAME}不见不散。

### 严苛播报文本规范（直接送入神经网络语音合成引擎）
- **绝对忠实于提供的今日素材**，严禁编造素材中没有的数据或发布事件；常见英文专有名词（OpenAI、Claude、Gemini、DeepSeek、Agent、NVIDIA 等）保留标准英文拼写，生僻英文缩写、复杂版本号或大额数字尽量写成自然顺口的中文口语（例如写成“二点六版本”“四万三千个”“两百亿美元”），让中文语音合成听起来像真人播音员一样标准流畅。
- **每个 segment 对应一个完整新闻话题或板块**（程序会自动按句号切分合成，无需人为拆成多个 segment，确保每声转场音效都精准落在“切换到下一条新闻”的节点上）。
- **禁止输出**任何括号动作提示（如“（笑）”、“[音乐渐强]”）、Markdown 符号（`**`、`#`、`-`）、序号列表（`1.`、`2.`）、播音指令提示语或网址链接。

### 严格 JSON 输出格式（仅返回纯 JSON）
{{
  "episode_title": "18~32字的精彩中文单集标题（提炼今天最重磅的 2 个焦点，不带日期前缀）",
  "summary": "65~110字的单集精彩简介，用于播客列表展示",
  "segments": [
    {{"section": "开场导览", "text": "早上好呀，欢迎收听今天的 MK 每日 AI 科技早报，我是{HOST_NAME}……"}},
    {{"section": "头条一 · ……", "text": "……"}}
  ]
}}

### 今日实时采集的国内外 AI 科技资讯素材
{news_block}
"""

    custom_model = os.environ.get("GEMINI_MODEL", "").strip()
    models_to_try = ([custom_model] if custom_model else []) + [
        m for m in GEMINI_SCRIPT_MODELS if m != custom_model
    ]

    last_err = None
    for model_id in models_to_try:
        endpoint = f"https://generativelanguage.googleapis.com/v1beta/models/{model_id}:generateContent?key={api_key}"
        payload = {
            "contents": [{"role": "user", "parts": [{"text": prompt}]}],
            "generationConfig": {
                "temperature": 0.72,
                "maxOutputTokens": 32768,
                "responseMimeType": "application/json",
                "thinkingConfig": {"thinkingBudget": 1024},
            },
        }
        for attempt in range(2):
            try:
                print(f"[llm] calling {model_id} (attempt {attempt + 1}, target={target_minutes_spec}, range={min_chars}-{max_chars} chars)...", flush=True)
                resp = requests.post(endpoint, json=payload, timeout=210)
                if resp.status_code == 400 and "thinkingConfig" in resp.text:
                    payload["generationConfig"].pop("thinkingConfig", None)
                    resp = requests.post(endpoint, json=payload, timeout=210)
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
                segments = data.get("segments") or []
                if len(segments) < 4:
                    last_err = f"{model_id} returned too few segments ({len(segments)})"
                    print(f"[llm] fallback -> {last_err}", flush=True)
                    break
                total_chars = sum(len(str(s.get("text", ""))) for s in segments)
                print(
                    f"[llm] success via {model_id} (finish={finish_reason}): "
                    f"{len(segments)} segments, {total_chars} chars, title={data.get('episode_title')}",
                    flush=True,
                )
                data["_model"] = model_id
                return data
            except Exception as exc:
                last_err = f"{model_id} exception: {exc}"
                print(f"[llm] fallback -> {last_err}", flush=True)
                break

    raise RuntimeError(f"All Gemini script models failed: {last_err}")


def sanitize_spoken_text(text: str) -> str:
    s = str(text or "")
    s = re.sub(r"[\(（\[【][^\)）\]】]{0,18}[\)）\]】]", "", s)
    s = re.sub(r"[*_`#>~]", "", s)
    s = re.sub(r"https?://\S+", "", s)
    s = re.sub(r"\s+", " ", s).strip()
    return s


def split_long_segment(text: str, max_chars: int = 440) -> List[str]:
    """Splits any extra-long segment on natural sentence punctuation so Gemini TTS keeps steady warm energy."""
    clean = sanitize_spoken_text(text)
    if len(clean) <= max_chars:
        return [clean] if clean else []
    sentences = [s.strip() for s in re.split(r"(?<=[。！？!?])", clean) if s.strip()]
    chunks: List[str] = []
    buf = ""
    for sent in sentences:
        if buf and len(buf) + len(sent) > max_chars:
            chunks.append(buf)
            buf = sent
        else:
            buf += sent
    if buf:
        chunks.append(buf)
    return chunks


def save_gemini_audio_bytes(raw_bytes: bytes, mime_type: str, out_wav: Path) -> None:
    mt = (mime_type or "").lower()
    if "wav" in mt or raw_bytes[:4] == b"RIFF":
        out_wav.write_bytes(raw_bytes)
        return
    # Raw linear PCM (audio/l16; rate=24000; channels=1)
    rate_m = re.search(r"rate=(\d+)", mt)
    ch_m = re.search(r"channels=(\d+)", mt)
    rate = int(rate_m.group(1)) if rate_m else 24000
    channels = int(ch_m.group(1)) if ch_m else 1
    with wave.open(str(out_wav), "wb") as wf:
        wf.setnchannels(channels)
        wf.setsampwidth(2)
        wf.setframerate(rate)
        wf.writeframes(raw_bytes)


def is_daily_quota_error(resp_text: str) -> bool:
    low = (resp_text or "").lower()
    return (
        "per day" in low
        or "perday" in low
        or bool(re.search(r"retry in \d+h", low))
    )


def synth_segment_gemini_tts(
    text: str,
    out_wav: Path,
    api_key: str,
    exhausted_models: set,
    preferred_model: Optional[str] = None,
) -> Optional[str]:
    """
    Synthesizes natural expressive female Chinese voice via full-quality Gemini Native TTS.
    - Immediately skips any model whose daily free quota (RPD) is exhausted (never wastes minutes retrying RPD!).
    - Locks onto `preferred_model` once chosen so ALL chunks in an episode share 100% identical voice & model.
    - On transient per-minute (RPM) 429, waits patiently across the 60s window to preserve voice consistency.
    - Sends ONLY pure spoken text to Gemini 3.8 / 3.1 TTS so no prompt instruction is ever spoken aloud.
    """
    ordered = []
    if preferred_model and preferred_model not in exhausted_models:
        ordered.append(preferred_model)
    for m in GEMINI_TTS_MODELS:
        if m not in ordered and m not in exhausted_models:
            ordered.append(m)

    rpm_waits = [15, 35, 65]
    for model_id in ordered:
        # Gemini 2.5 preview TTS requires a tiny explicit transcript cue; 3.8 & 3.1 accept pure text cleanly
        user_text = f"请朗读：\n{text}" if model_id.startswith("gemini-2.5") else text
        payload = {
            "contents": [{"role": "user", "parts": [{"text": user_text}]}],
            "generationConfig": {
                "responseModalities": ["AUDIO"],
                "speechConfig": {
                    "voiceConfig": {
                        "prebuiltVoiceConfig": {
                            "voiceName": GEMINI_TTS_VOICE,
                        }
                    }
                },
            },
        }
        endpoint = f"https://generativelanguage.googleapis.com/v1beta/models/{model_id}:generateContent?key={api_key}"
        max_attempts = len(rpm_waits) + 1
        for attempt in range(max_attempts):
            try:
                resp = requests.post(endpoint, json=payload, timeout=160)
                if resp.status_code == 429:
                    if is_daily_quota_error(resp.text):
                        print(f"[tts-gemini] {model_id} daily RPD quota exhausted -> skipping immediately", flush=True)
                        exhausted_models.add(model_id)
                        break
                    if attempt < max_attempts - 1:
                        wait_s = rpm_waits[attempt]
                        print(
                            f"[tts-gemini] {model_id} RPM 429, waiting {wait_s}s "
                            f"(attempt {attempt + 1}/{max_attempts})...",
                            flush=True,
                        )
                        time.sleep(wait_s)
                        continue
                    print(f"[tts-gemini] {model_id} RPM retries exhausted, trying next full model...", flush=True)
                    break
                if resp.status_code == 503:
                    if attempt < 2:
                        time.sleep(8)
                        continue
                    break
                if resp.status_code != 200:
                    print(f"[tts-gemini] {model_id} HTTP {resp.status_code}: {resp.text[:180]}", flush=True)
                    break
                body = resp.json()
                parts = (body.get("candidates") or [{}])[0].get("content", {}).get("parts") or []
                for p in parts:
                    inline = p.get("inlineData") or p.get("inline_data")
                    if inline and inline.get("data"):
                        raw = base64.b64decode(inline["data"])
                        if len(raw) > 2000:
                            save_gemini_audio_bytes(raw, inline.get("mimeType") or inline.get("mime_type") or "", out_wav)
                            return model_id
                break
            except Exception as exc:
                print(f"[tts-gemini] {model_id} error: {exc}", flush=True)
                if attempt < 2:
                    time.sleep(5)
                    continue
                break
    return None


async def synth_segment_edge_fallback(text: str, out_wav: Path) -> str:
    tmp_mp3 = out_wav.with_suffix(".edge.mp3")
    for attempt in range(4):
        try:
            comm = edge_tts.Communicate(text=text, voice=EDGE_FALLBACK_VOICE, rate="+0%", pitch="+0Hz")
            await comm.save(str(tmp_mp3))
            if tmp_mp3.exists() and tmp_mp3.stat().st_size > 800:
                normalize_to_wav(tmp_mp3, out_wav)
                return f"edge-tts:{EDGE_FALLBACK_VOICE}"
        except Exception as exc:
            print(f"[tts-edge] attempt {attempt + 1} failed: {exc}", flush=True)
            await asyncio.sleep(1.2 * (attempt + 1))
    raise RuntimeError("Both Gemini TTS and Edge-TTS fallback failed")


def normalize_to_wav(src: Path, dst: Path, trim_silence: bool = True) -> None:
    """Normalizes audio to 44.1kHz stereo PCM16 WAV and optionally trims leading/trailing dead air for exact LRC sync."""
    if trim_silence:
        try:
            subprocess.run(
                [
                    "ffmpeg",
                    "-y",
                    "-loglevel",
                    "error",
                    "-i",
                    str(src),
                    "-af",
                    "silenceremove=start_periods=1:start_threshold=-42dB:start_silence=0.04,"
                    "areverse,"
                    "silenceremove=start_periods=1:start_threshold=-42dB:start_silence=0.06,"
                    "areverse",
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
            if dst.exists() and dst.stat().st_size > 20000:
                return
        except Exception:
            pass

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


def get_duration_sec(path: Path) -> float:
    if path.suffix.lower() == ".mp3":
        try:
            return float(MP3(str(path)).info.length)
        except Exception:
            pass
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


def make_silence_wav(duration_sec: float, out_wav: Path) -> None:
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
            "pcm_s16le",
            str(out_wav),
        ],
        check=True,
    )


def format_lrc_ts(sec: float) -> str:
    ms_total = max(0, int(round(sec * 1000)))
    m = ms_total // 60000
    s = (ms_total % 60000) // 1000
    cs = (ms_total % 1000) // 10
    return f"[{m:02d}:{s:02d}.{cs:02d}]"


def estimate_sentence_weight(sentence: str) -> float:
    """Estimates realistic Chinese + English spoken duration weight including punctuation breath pauses."""
    weight = 0.0
    for ch in sentence:
        code = ord(ch)
        if 0x4E00 <= code <= 0x9FFF:
            weight += 1.0
        elif ch.isdigit():
            weight += 0.72
        elif ("a" <= ch.lower() <= "z"):
            weight += 0.26
        elif ch in "，、；：,:":
            weight += 1.65
        elif ch in "。！？!?":
            weight += 2.6
        elif ch in "—…":
            weight += 1.2
    return max(1.5, weight)


def detect_pause_valleys(wav_path: Path, frame_ms: int = 20) -> List[Tuple[float, float, float]]:
    """
    Scans a 16-bit PCM WAV file's short-time RMS energy envelope to locate genuine inter-sentence
    vocal breath pauses. Returns list of (start_sec, end_sec, score).
    """
    try:
        with wave.open(str(wav_path), "rb") as wf:
            n_ch = wf.getnchannels()
            rate = wf.getframerate()
            sampwidth = wf.getsampwidth()
            if sampwidth != 2 or rate <= 0:
                return []
            raw = wf.readframes(wf.getnframes())
    except Exception:
        return []

    samples = array.array("h")
    samples.frombytes(raw)
    step = max(1, int(rate * frame_ms / 1000)) * n_ch
    total_vals = len(samples)
    if total_vals < step * 10:
        return []

    rms_list: List[float] = []
    # Stride by 2 samples for speed while keeping accurate energy envelope
    for i in range(0, total_vals - step + 1, step):
        acc = 0.0
        cnt = 0
        for j in range(i, i + step, 2):
            v = samples[j]
            acc += v * v
            cnt += 1
        rms_list.append(math.sqrt(acc / max(1, cnt)))

    if not rms_list:
        return []

    sorted_rms = sorted(rms_list)
    speech_ref = sorted_rms[int(len(sorted_rms) * 0.75)]
    if speech_ref < 120.0:
        return []

    # Quiet pause threshold ~ -21 dB relative to active speech energy
    thresh = max(90.0, speech_ref * 0.09)
    frame_sec = frame_ms / 1000.0
    valleys: List[Tuple[float, float, float]] = []

    in_valley = False
    v_start = 0
    v_min = thresh
    for idx, r in enumerate(rms_list):
        if r < thresh:
            if not in_valley:
                in_valley = True
                v_start = idx
                v_min = r
            else:
                if r < v_min:
                    v_min = r
        else:
            if in_valley:
                v_len_frames = idx - v_start
                if v_len_frames >= 5:  # >= 100ms genuine pause
                    st = v_start * frame_sec
                    ed = idx * frame_sec
                    depth = max(0.1, 1.0 - (v_min / thresh))
                    score = (ed - st) * (0.6 + 0.8 * depth)
                    valleys.append((st, ed, score))
                in_valley = False
    return valleys


def append_aligned_lrc(
    lrc_lines: List[str],
    section: str,
    text: str,
    wav_path: Path,
    start_sec: float,
    dur_sec: float,
) -> None:
    """
    Aligns each sentence's LRC timestamp tightly to the real vocal pause valley in `wav_path`,
    using spoken-syllable weighting + bounded waveform pause-snapping.
    """
    sentences = [s.strip() for s in re.split(r"(?<=[。！？!?])", text) if s.strip()]
    if not sentences:
        return
    if section:
        lrc_lines.append(f"{format_lrc_ts(start_sec)}【{section}】")

    if len(sentences) == 1:
        lrc_lines.append(f"{format_lrc_ts(start_sec)}{sentences[0]}")
        return

    weights = [estimate_sentence_weight(s) for s in sentences]
    total_w = sum(weights)
    valleys = detect_pause_valleys(wav_path)

    # Compute exact local start offsets for each sentence inside this WAV chunk
    offsets = [0.0]
    cum_w = 0.0
    for idx in range(len(sentences) - 1):
        cum_w += weights[idx]
        pred_t = dur_sec * (cum_w / total_w)
        min_t = max(offsets[-1] + 0.55, pred_t - 2.35)
        max_t = min(dur_sec - 0.35, pred_t + 2.35)

        best_t = pred_t
        best_metric = -1e9
        for v_st, v_ed, v_score in valleys:
            # Anchor next sentence start just as the breath pause finishes (v_ed - 0.04s)
            cand_t = max(v_st, v_ed - 0.04)
            if min_t <= cand_t <= max_t:
                dist = abs(cand_t - pred_t)
                metric = v_score - 0.14 * dist
                if metric > best_metric:
                    best_metric = metric
                    best_t = cand_t

        best_t = max(offsets[-1] + 0.45, min(dur_sec - 0.25, best_t))
        offsets.append(best_t)

    for s, off in zip(sentences, offsets):
        lrc_lines.append(f"{format_lrc_ts(start_sec + off)}{s}")


def build_bgm_bed(total_dur: float, tmp_dir: Path) -> Tuple[Path, bool]:
    """
    Builds a lush, non-repetitive studio BGM audio bed spanning `total_dur` seconds:
    - Automatically discovers all audio tracks inside `scripts/ai-daily-podcast/bgm/` (user can drop in custom MP3s!)
    - Loudness-normalizes each track, applies gentle vocal-pocket EQ, and crossfades smoothly between tracks
    - Falls back to procedural lo-fi Rhodes loop only if `bgm/` has no audio files.
    Returns (bgm_wav_path, used_studio_tracks).
    """
    bgm_dir = Path(__file__).resolve().parent / "bgm"
    tracks = (
        sorted(p for p in bgm_dir.iterdir() if p.is_file() and p.suffix.lower() in AUDIO_EXTS)
        if bgm_dir.exists()
        else []
    )
    out_bgm = tmp_dir / "bgm_full.wav"

    if not tracks:
        print("[bgm] no files in bgm/, falling back to procedural lo-fi Rhodes loop...", flush=True)
        loop_wav = tmp_dir / "bgm_loop.wav"
        generate_lofi_bgm_loop(loop_wav)
        subprocess.run(
            [
                "ffmpeg",
                "-y",
                "-loglevel",
                "error",
                "-stream_loop",
                "-1",
                "-i",
                str(loop_wav),
                "-t",
                f"{total_dur + 2.0:.3f}",
                "-ar",
                "44100",
                "-ac",
                "2",
                "-c:a",
                "pcm_s16le",
                str(out_bgm),
            ],
            check=True,
        )
        return out_bgm, False

    print(f"[bgm] building multi-track studio BGM bed from {len(tracks)} track(s): {[p.name for p in tracks]}", flush=True)
    # Normalize each track once to -16 LUFS + soft warm vocal-pocket EQ (preserves hi-fi warmth without fighting speech)
    prepared: List[Tuple[Path, float]] = []
    for idx, tr in enumerate(tracks):
        norm_tr = tmp_dir / f"bgm_track_{idx:02d}.wav"
        subprocess.run(
            [
                "ffmpeg",
                "-y",
                "-loglevel",
                "error",
                "-i",
                str(tr),
                "-af",
                "highpass=f=45,equalizer=f=2200:t=q:w=1.2:g=-3.5,lowpass=f=6800,loudnorm=I=-16:TP=-2:LRA=11",
                "-ar",
                "44100",
                "-ac",
                "2",
                "-c:a",
                "pcm_s16le",
                str(norm_tr),
            ],
            check=True,
        )
        prepared.append((norm_tr, get_duration_sec(norm_tr)))

    # Assemble playlist covering total_dur + 4s with smooth 3.5s crossfades between tracks
    seq: List[Tuple[Path, float]] = []
    acc_dur = 0.0
    xfade = 3.5
    ti = 0
    while acc_dur < total_dur + 4.0:
        p_wav, p_dur = prepared[ti % len(prepared)]
        seq.append((p_wav, p_dur))
        acc_dur += p_dur if len(seq) == 1 else max(1.0, p_dur - xfade)
        ti += 1
        if len(seq) >= 12:
            break

    if len(seq) == 1:
        subprocess.run(
            [
                "ffmpeg",
                "-y",
                "-loglevel",
                "error",
                "-i",
                str(seq[0][0]),
                "-t",
                f"{total_dur + 2.0:.3f}",
                "-c:a",
                "pcm_s16le",
                str(out_bgm),
            ],
            check=True,
        )
    else:
        cmd = ["ffmpeg", "-y", "-loglevel", "error"]
        for p_wav, _ in seq:
            cmd.extend(["-i", str(p_wav)])
        fc_parts: List[str] = []
        prev_label = "[0:a]"
        for i in range(1, len(seq)):
            out_label = f"[xf{i}]"
            fc_parts.append(f"{prev_label}[{i}:a]acrossfade=d={xfade}:c1=tri:c2=tri{out_label}")
            prev_label = out_label
        fc_parts.append(f"{prev_label}atrim=0:{total_dur + 2.0:.3f},asetpts=PTS-STARTPTS[bgm_out]")
        cmd.extend(["-filter_complex", ";".join(fc_parts), "-map", "[bgm_out]", "-c:a", "pcm_s16le", str(out_bgm)])
        subprocess.run(cmd, check=True)

    return out_bgm, True


def build_transition_stinger(out_wav: Path, tmp_dir: Path) -> float:
    """
    Loads a user-provided custom transition sound effect from `scripts/ai-daily-podcast/sfx/`
    (preferring `transition.*`, or the first audio file found), normalizes its loudness with clean
    breathing padding so it never collides with speech. Falls back to the built-in marimba chime.
    """
    sfx_dir = Path(__file__).resolve().parent / "sfx"
    custom_sfx: Optional[Path] = None
    if sfx_dir.exists():
        candidates = sorted(p for p in sfx_dir.iterdir() if p.is_file() and p.suffix.lower() in AUDIO_EXTS)
        for p in candidates:
            if p.stem.lower().startswith("transition"):
                custom_sfx = p
                break
        if custom_sfx is None and candidates:
            custom_sfx = candidates[0]

    if custom_sfx is not None:
        print(f"[sfx] using custom transition sound effect: {custom_sfx.name}", flush=True)
        subprocess.run(
            [
                "ffmpeg",
                "-y",
                "-loglevel",
                "error",
                "-i",
                str(custom_sfx),
                "-af",
                "silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.02,"
                "loudnorm=I=-17:TP=-2:LRA=9,"
                "adelay=180|180,apad=pad_dur=0.22",
                "-ar",
                "44100",
                "-ac",
                "2",
                "-c:a",
                "pcm_s16le",
                str(out_wav),
            ],
            check=True,
        )
        return get_duration_sec(out_wav)

    return generate_transition_chime(out_wav)


async def synthesize_and_mix_episode(
    segments: List[Dict[str, str]],
    api_key: str,
    out_mp3: Path,
    out_lrc: Path,
) -> Tuple[int, int, str]:
    """
    Synthesizes all solo female segments via full `gemini-3.8-flash-tts` (strict voice consistency),
    stitches with custom/built-in editorial transition stingers, aligns sentence-level LRC timestamps
    against real vocal breath pauses, and mixes a lush multi-track BGM bed with broadcast ducking.
    """
    with tempfile.TemporaryDirectory(prefix="mk_ai_solo_") as tmp:
        tmp_dir = Path(tmp)

        # Keep each chapter intact (up to ~780 chars/chunk) so an entire 12-18 min episode fits inside
        # ONLY 7-9 TTS requests (fitting 100% inside gemini-3.8-flash-tts's 10 RPD daily free quota!).
        # Waveform pause-valley alignment still locks every single sentence's LRC timestamp cleanly.
        chunks: List[Tuple[str, str, bool]] = []  # (section_label, text, is_new_section)
        for seg in segments:
            sec_title = sanitize_spoken_text(seg.get("section", ""))
            sub_texts = split_long_segment(seg.get("text", ""), max_chars=780)
            for ci, txt in enumerate(sub_texts):
                chunks.append((sec_title if ci == 0 else "", txt, ci == 0))

        print(f"[tts] synthesizing {len(chunks)} chapter chunks with full Gemini Native TTS ({GEMINI_TTS_VOICE})...", flush=True)
        tts_engines_used = set()
        exhausted_models: set = set()
        sticky_model: Optional[str] = None
        wav_segments: List[Tuple[str, str, bool, Path, float]] = []

        for idx, (sec_title, txt, is_new_sec) in enumerate(chunks):
            raw_wav = tmp_dir / f"raw_{idx:03d}.wav"
            norm_wav = tmp_dir / f"seg_{idx:03d}.wav"
            engine = synth_segment_gemini_tts(
                txt,
                raw_wav,
                api_key,
                exhausted_models=exhausted_models,
                preferred_model=sticky_model,
            )
            if engine:
                sticky_model = engine
                normalize_to_wav(raw_wav, norm_wav, trim_silence=True)
                tts_engines_used.add(engine)
            else:
                engine = await synth_segment_edge_fallback(txt, norm_wav)
                tts_engines_used.add(engine)
            dur = get_duration_sec(norm_wav)
            print(f"[tts] chunk {idx + 1}/{len(chunks)} ({len(txt)} chars -> {dur:.1f}s) via {engine}", flush=True)
            wav_segments.append((sec_title, txt, is_new_sec, norm_wav, dur))
            # Respectful pacing between requests to stay smoothly inside free-tier RPM
            if idx < len(chunks) - 1:
                await asyncio.sleep(3.5)

        # Assemble voice track with generous intro music lead-in (3.8s), custom/built-in news-transition
        # stinger between chapters, intra-section pauses (0.35s), and warm outro tail (4.5s)
        lead_in_sec = 3.8
        para_gap_sec = 0.35
        outro_tail_sec = 4.5

        sil_lead = tmp_dir / "sil_lead.wav"
        chime_sec = tmp_dir / "transition_chime.wav"
        sil_para = tmp_dir / "sil_para.wav"
        sil_outro = tmp_dir / "sil_outro.wav"
        make_silence_wav(lead_in_sec, sil_lead)
        section_gap_sec = build_transition_stinger(chime_sec, tmp_dir)
        make_silence_wav(para_gap_sec, sil_para)
        make_silence_wav(outro_tail_sec, sil_outro)

        concat_entries: List[Path] = [sil_lead]
        lrc_lines: List[str] = [f"[00:00.00]MK 每日 AI 科技早报 · 主播 {HOST_NAME}"]
        cursor = lead_in_sec

        for idx, (sec_title, txt, is_new_sec, norm_wav, dur) in enumerate(wav_segments):
            if idx > 0:
                if is_new_sec:
                    concat_entries.append(chime_sec)
                    cursor += section_gap_sec
                else:
                    concat_entries.append(sil_para)
                    cursor += para_gap_sec
            append_aligned_lrc(lrc_lines, sec_title, txt, norm_wav, cursor, dur)
            concat_entries.append(norm_wav)
            cursor += dur

        concat_entries.append(sil_outro)
        total_dur = cursor + outro_tail_sec

        concat_list = tmp_dir / "voice_concat.txt"
        concat_list.write_text(
            "\n".join(f"file '{p.as_posix()}'" for p in concat_entries),
            encoding="utf-8",
        )
        voice_wav = tmp_dir / "voice_full.wav"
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
                "highpass=f=80,loudnorm=I=-16:TP=-1.5:LRA=9",
                "-ar",
                "44100",
                "-ac",
                "2",
                "-c:a",
                "pcm_s16le",
                str(voice_wav),
            ],
            check=True,
        )

        # Build lush non-repeating multi-track studio BGM bed (or fallback lo-fi loop)
        bgm_full, used_studio_bgm = build_bgm_bed(total_dur, tmp_dir)

        # Mix voice + rich multi-track BGM with broadcast sidechain ducking:
        # - Intro/pauses/outro: comfortable warm café jazz presence (~-21 dBFS)
        # - During active speech: smooth ~7 dB ducking (~-28 dBFS, ~12 dB below voice)
        bgm_vol = 0.25 if used_studio_bgm else 0.34
        fade_out_start = max(1.0, total_dur - 3.6)
        filter_complex = (
            f"[0:a]asplit=2[voice_main][voice_sc];"
            f"[1:a]atrim=0:{total_dur:.3f},asetpts=PTS-STARTPTS,"
            f"volume={bgm_vol:.2f},"
            f"afade=t=in:st=0:d=1.8,"
            f"afade=t=out:st={fade_out_start:.3f}:d=3.4[bgm_base];"
            f"[bgm_base][voice_sc]sidechaincompress=threshold=0.045:ratio=2.8:attack=90:release=680:makeup=1[bgm_ducked];"
            f"[voice_main][bgm_ducked]amix=inputs=2:duration=first:dropout_transition=0:normalize=0,"
            f"alimiter=limit=0.95[mixed]"
        )

        subprocess.run(
            [
                "ffmpeg",
                "-y",
                "-loglevel",
                "error",
                "-i",
                str(voice_wav),
                "-i",
                str(bgm_full),
                "-filter_complex",
                filter_complex,
                "-map",
                "[mixed]",
                "-c:a",
                "libmp3lame",
                "-b:a",
                "128k",
                "-ar",
                "44100",
                str(out_mp3),
            ],
            check=True,
        )

        out_lrc.write_text("\n".join(lrc_lines) + "\n", encoding="utf-8")
        dur_sec = int(round(get_duration_sec(out_mp3)))
        size_bytes = out_mp3.stat().st_size
        tts_summary = "+".join(sorted(tts_engines_used))
        print(
            f"[audio] mastered {out_mp3.name}: {dur_sec // 60}m{dur_sec % 60:02d}s "
            f"({size_bytes / 1024 / 1024:.2f} MB) | tts={tts_summary}",
            flush=True,
        )
        return dur_sec, size_bytes, tts_summary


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
    <description>每日 07:30 · 主播{HOST_NAME}深度解读国内外 AI 与前沿科技</description>
    <copyright>BGM: Kevin MacLeod (incompetech.com), CC-BY 4.0</copyright>
    <lastBuildDate>{xml_escape(now_rfc)}</lastBuildDate>
    <itunes:author>{HOST_NAME} · MK音乐</itunes:author>
    <itunes:subtitle>每日国内外 AI 大模型与前沿科技深度语音早报</itunes:subtitle>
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
        print(f"[supabase] cleanup warning: {exc}", flush=True)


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

    target_minutes_spec = os.environ.get("TARGET_MINUTES", "auto").strip() or "auto"

    now_bj = datetime.now(BEIJING_TZ)
    date_slug = now_bj.strftime("%Y-%m-%d")
    date_prefix = f"{now_bj.month}月{now_bj.day}日"

    out_dir = Path(os.environ.get("OUTPUT_DIR", "out_podcast"))
    out_dir.mkdir(parents=True, exist_ok=True)

    # 1. Gather today's domestic & international AI news
    news_items = collect_recent_ai_news(now_bj)
    if not news_items:
        raise RuntimeError("No AI news items fetched from RSS feeds")

    # 2. Generate rich solo female broadcast script (dynamic 10~20 min by default)
    script = call_gemini_solo_script(news_items, now_bj, api_key, target_minutes_spec)
    raw_title = str(script.get("episode_title") or "国内外大模型与 AI 前沿早报").strip()
    ep_title = f"{date_prefix} · {raw_title}"
    summary = str(script.get("summary") or f"女主播{HOST_NAME}每日深度播报国内外 AI 大模型动态。").strip()
    segments = script["segments"]

    # 3. Synthesize broadcast-grade MP3 (Gemini 3.8 Native TTS + warm ducked lo-fi BGM) + synced LRC
    # Include HHMM suffix so same-day regenerations cleanly bypass CDN/player audio cache while keeping .mp3/.lrc pairing intact
    time_tag = now_bj.strftime("%H%M")
    mp3_name = f"mk-ai-{date_slug}-{time_tag}.mp3"
    lrc_name = f"mk-ai-{date_slug}-{time_tag}.lrc"
    out_mp3 = out_dir / mp3_name
    out_lrc = out_dir / lrc_name
    (out_dir / f"mk-ai-{date_slug}.json").write_text(
        json.dumps(script, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )

    dur_sec, size_bytes, tts_engine = await synthesize_and_mix_episode(segments, api_key, out_mp3, out_lrc)

    if dry_run or not supabase_service_key:
        print(f"[done] local build complete at {out_mp3}", flush=True)
        return

    # 4. Upload cover, MP3, LRC, rolling episodes.json & RSS feed.xml to Supabase Storage
    public_base = f"{supabase_url}/storage/v1/object/public/{bucket}"
    script_dir = Path(__file__).resolve().parent
    cover_local = script_dir / "cover.jpg"
    if cover_local.exists():
        supabase_upload(supabase_url, supabase_service_key, bucket, "cover.jpg", cover_local.read_bytes(), "image/jpeg", "86400")

    mp3_obj = f"episodes/{mp3_name}"
    lrc_obj = f"episodes/{lrc_name}"
    audio_url = supabase_upload(supabase_url, supabase_service_key, bucket, mp3_obj, out_mp3.read_bytes(), "audio/mpeg", "300")
    lrc_url = supabase_upload(supabase_url, supabase_service_key, bucket, lrc_obj, out_lrc.read_bytes(), "text/plain; charset=utf-8", "300")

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
        "tts": tts_engine,
    }

    replaced_same_day = [e for e in existing if e.get("id") == ep_id]
    merged = [new_entry] + [e for e in existing if e.get("id") != ep_id]
    kept = merged[:MAX_STORED_EPISODES]
    evicted = merged[MAX_STORED_EPISODES:]

    to_del = []
    for old in replaced_same_day + evicted:
        if old.get("mp3Path") and old["mp3Path"] != mp3_obj:
            to_del.append(old["mp3Path"])
        if old.get("lrcPath") and old["lrcPath"] != lrc_obj:
            to_del.append(old["lrcPath"])
    if to_del:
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
        "120",
    )
    feed_url = supabase_upload(
        supabase_url,
        supabase_service_key,
        bucket,
        "feed.xml",
        feed_xml.encode("utf-8"),
        "application/rss+xml; charset=utf-8",
        "120",
    )
    print(f"[published] RSS feed live at: {feed_url}", flush=True)
    print(f"[published] Today's episode: {ep_title} ({dur_sec // 60}m{dur_sec % 60:02d}s) -> {audio_url}", flush=True)


if __name__ == "__main__":
    asyncio.run(main())
