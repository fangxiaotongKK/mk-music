package com.mk.music.data.radio

import com.mk.music.data.model.RadioCategory
import com.mk.music.data.model.RadioStation

/**
 * 50+ live-verified, ad-free / public domestic Chinese FM broadcasts, News & Finance streams,
 * AI & Tech podcasts, Chinese Music FM stations, Storytelling/Crosstalk channels, Sleep audio,
 * and curated global picks.
 */
object BuiltInRadios {
    val stations: List<RadioStation> = listOf(
        // ==================== 新闻资讯 (国内新闻直播 + 每日最新资讯早报) ====================
        RadioStation(
            id = "cn_sheng_espresso",
            name = "声动早咖啡",
            subtitle = "每日中文商业与最新科技资讯早报",
            category = RadioCategory.NEWS,
            streamUrl = "https://feeds.fireside.fm/sheng-espresso/rss",
            isRssPodcast = true,
            accentHexStart = 0xFF3D281D,
            accentHexEnd = 0xFF8C5A3C
        ),
        RadioStation(
            id = "cn_cnr1_zgzs",
            name = "CNR-1 中国之声",
            subtitle = "中央广播电视总台 · 全国权威实时新闻直播",
            category = RadioCategory.NEWS,
            streamUrl = "https://ngcdn001.cnr.cn/live/zgzs/index.m3u8",
            accentHexStart = 0xFF421C22,
            accentHexEnd = 0xFF87353F
        ),
        RadioStation(
            id = "cn_cctv13_news",
            name = "CCTV-13 新闻频道（伴音）",
            subtitle = "央视 24 小时滚动国内外最新热点新闻",
            category = RadioCategory.NEWS,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv13_2.m3u8",
            accentHexStart = 0xFF1D2940,
            accentHexEnd = 0xFF3D5987
        ),
        RadioStation(
            id = "cn_replay_news_zh",
            name = "中文 5 分钟快讯台",
            subtitle = "每 5 分钟滚动播报最新中文要闻与时讯",
            category = RadioCategory.NEWS,
            streamUrl = "https://replaynewszh.ice.infomaniak.ch/replaynewszh-128.mp3",
            accentHexStart = 0xFF28243D,
            accentHexEnd = 0xFF5D528C
        ),
        RadioStation(
            id = "cn_cri_905",
            name = "环球资讯广播 FM 90.5",
            subtitle = "北京 · 全球财经与国际热点实时追踪",
            category = RadioCategory.NEWS,
            streamUrl = "http://sk.cri.cn/905.m3u8",
            accentHexStart = 0xFF18313D,
            accentHexEnd = 0xFF386B82
        ),
        RadioStation(
            id = "cn_yicai_finance",
            name = "第一财经广播",
            subtitle = "上海 · 实时股市、宏观经济与商业资讯",
            category = RadioCategory.NEWS,
            streamUrl = "http://lhttp.qingting.fm/live/276/64k.mp3",
            accentHexStart = 0xFF2B2B1E,
            accentHexEnd = 0xFF6B643D
        ),
        RadioStation(
            id = "cn_cctv2_finance",
            name = "CCTV-2 财经频道（伴音）",
            subtitle = "央视财经实时报道与深度市场解析",
            category = RadioCategory.NEWS,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv2_2.m3u8",
            accentHexStart = 0xFF1E332B,
            accentHexEnd = 0xFF427360
        ),
        RadioStation(
            id = "cn_bj_news",
            name = "北京新闻广播 FM 94.5",
            subtitle = "首都实时政务、民生与热点资讯",
            category = RadioCategory.NEWS,
            streamUrl = "https://lhttp.qtfm.cn/live/339/64k.mp3",
            accentHexStart = 0xFF332329,
            accentHexEnd = 0xFF704857
        ),
        RadioStation(
            id = "cn_sh_news",
            name = "上海新闻广播",
            subtitle = "长三角实时新闻、城市资讯与评论",
            category = RadioCategory.NEWS,
            streamUrl = "http://lhttp.qingting.fm/live/270/64k.mp3",
            accentHexStart = 0xFF1E2D3D,
            accentHexEnd = 0xFF456482
        ),
        RadioStation(
            id = "cn_gd_zhujiang",
            name = "广东珠江经济台",
            subtitle = "大湾区实时经济资讯与民生广播",
            category = RadioCategory.NEWS,
            streamUrl = "https://lhttp.qtfm.cn/live/1259/64k.mp3",
            accentHexStart = 0xFF263324,
            accentHexEnd = 0xFF54734E
        ),
        RadioStation(
            id = "cn_ajmide_news",
            name = "新闻听天下",
            subtitle = "全天候热点快报与深度资讯音频流",
            category = RadioCategory.NEWS,
            streamUrl = "https://rscdn.ajmide.com/r_3067/nglive_3067.m3u8",
            accentHexStart = 0xFF242B38,
            accentHexEnd = 0xFF4E5E7A
        ),
        RadioStation(
            id = "cn_cctv4_intl",
            name = "CCTV-4 中文国际（伴音）",
            subtitle = "全球华人新闻与今日关注实时伴音",
            category = RadioCategory.NEWS,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv4_2.m3u8",
            accentHexStart = 0xFF362222,
            accentHexEnd = 0xFF754747
        ),

        // ==================== AI 科技 (中文 AI / 硅谷 / 极客最新播客) ====================
        RadioStation(
            id = "ai_sv101",
            name = "硅谷101",
            subtitle = "中文前沿 AI 浪潮、大模型与硅谷深度访谈",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://feeds.fireside.fm/sv101/rss",
            isRssPodcast = true,
            accentHexStart = 0xFF1A2238,
            accentHexEnd = 0xFF46558A
        ),
        RadioStation(
            id = "ai_pythonhunter",
            name = "捕蛇者说",
            subtitle = "中文硬核 AI 开发、Python 与前沿技术对话",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://pythonhunter.org/episodes/feed.xml",
            isRssPodcast = true,
            accentHexStart = 0xFF142E2B,
            accentHexEnd = 0xFF2D756C
        ),
        RadioStation(
            id = "ai_kernelpanic",
            name = "内核恐慌",
            subtitle = "中文知名极客科技、系统底层与 AI 趋势漫谈",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://pan.icu/feed",
            isRssPodcast = true,
            accentHexStart = 0xFF251E36,
            accentHexEnd = 0xFF5D4687
        ),
        RadioStation(
            id = "ai_fengyan",
            name = "枫言枫语",
            subtitle = "中文独立开发、产品思考与 AI 工具实战",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://justinyan.me/feed/podcast",
            isRssPodcast = true,
            accentHexStart = 0xFF2B241C,
            accentHexEnd = 0xFF735D45
        ),
        RadioStation(
            id = "ai_latent_space",
            name = "Latent Space · AI Engineer",
            subtitle = "全球大模型与 AI 工程最前沿（英文原声）",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://api.substack.com/feed/podcast/1084089.rss",
            isRssPodcast = true,
            accentHexStart = 0xFF1D1B30,
            accentHexEnd = 0xFF5A438A
        ),
        RadioStation(
            id = "ai_practical_ai",
            name = "Practical AI",
            subtitle = "开源模型、机器学习与实战落地（英文）",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://changelog.com/practicalai/feed",
            isRssPodcast = true,
            accentHexStart = 0xFF1A2F38,
            accentHexEnd = 0xFF3E6F82
        ),

        // ==================== 华语音乐 (国内热门音乐直播 FM) ====================
        RadioStation(
            id = "cn_cnr3_music",
            name = "CNR-3 音乐之声",
            subtitle = "中央广播电视总台 · 华语流行金曲 24h 直播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://ngcdn001.cnr.cn/live/yyzs/index.m3u8",
            accentHexStart = 0xFF361F2E,
            accentHexEnd = 0xFF7A4465
        ),
        RadioStation(
            id = "cn_sh_donggan101",
            name = "上海动感101 FM 101.7",
            subtitle = "华语流行榜与东方风云榜旗舰音乐台",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qingting.fm/live/274/64k.mp3",
            accentHexStart = 0xFF29213D,
            accentHexEnd = 0xFF614991
        ),
        RadioStation(
            id = "cn_bj_music974",
            name = "北京音乐广播 FM 97.4",
            subtitle = "中国歌曲排行榜 · 全天候流行音乐直播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/332/64k.mp3",
            accentHexStart = 0xFF1F2D3A,
            accentHexEnd = 0xFF476985
        ),
        RadioStation(
            id = "cn_fm891_hd",
            name = "891 线上音乐台（192k 高清）",
            subtitle = "高码率 AAC 无损质感 · 华语与欧美精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://live.fm891.net/192k.aac",
            accentHexStart = 0xFF1B3330,
            accentHexEnd = 0xFF3D756D
        ),
        RadioStation(
            id = "cn_gd_music",
            name = "广东音乐之声",
            subtitle = "粤语金曲与华语新歌 · 岭南人气音乐台",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1260/64k.mp3",
            accentHexStart = 0xFF38291E,
            accentHexEnd = 0xFF7D5A3F
        ),
        RadioStation(
            id = "cn_sh_1037",
            name = "上海经典金曲 FM 103.7",
            subtitle = "Love Radio · 浪漫经典与都市流行",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/273/64k.mp3",
            accentHexStart = 0xFF3B222A,
            accentHexEnd = 0xFF854B5E
        ),
        RadioStation(
            id = "cn_asiafm_pop",
            name = "AsiaFM 亚洲音乐台",
            subtitle = "24 小时热歌联播 · 华语日韩流行精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://live.xmcdn.com/live/764/64.m3u8",
            accentHexStart = 0xFF1D243B,
            accentHexEnd = 0xFF48578A
        ),
        RadioStation(
            id = "cn_huaiji_music",
            name = "怀集音乐之声",
            subtitle = "广东高人气华语与粤语流行音乐直播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qingting.fm/live/4804/64k.mp3",
            accentHexStart = 0xFF21323A,
            accentHexEnd = 0xFF4B7182
        ),
        RadioStation(
            id = "cn_js_classicpop",
            name = "江苏经典流行音乐广播",
            subtitle = "怀旧金曲与时代经典流行精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/4938/64k.mp3",
            accentHexStart = 0xFF2E271E,
            accentHexEnd = 0xFF6B5942
        ),
        RadioStation(
            id = "cn_qingchen_music",
            name = "清晨音乐台",
            subtitle = "轻快舒缓华语流行 · 开启好心情",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qingting.fm/live/4915/64k.mp3",
            accentHexStart = 0xFF1E332C,
            accentHexEnd = 0xFF467867
        ),
        RadioStation(
            id = "cn_liangguang_oldies",
            name = "两广之声音乐台",
            subtitle = "经典港乐、粤语金曲与怀旧老歌",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/20500149/64k.mp3",
            accentHexStart = 0xFF33262C,
            accentHexEnd = 0xFF755263
        ),
        RadioStation(
            id = "cn_hn_tianlai",
            name = "天籁之音 · 经典正流行",
            subtitle = "河南广电 · 全天高质量华语流行精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "http://play-radio-stream3.hndt.com/now/WUBA5hW2/chunklist.m3u8",
            accentHexStart = 0xFF242C3D,
            accentHexEnd = 0xFF516387
        ),

        // ==================== 国内FM (交通 / 城市综合特色台) ====================
        RadioStation(
            id = "cn_bj_traffic",
            name = "北京交通广播 FM 103.9",
            subtitle = "一路畅通 · 实时路况、脱口秀与好歌伴行",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qingting.fm/live/336/64k.mp3",
            accentHexStart = 0xFF1E2B38,
            accentHexEnd = 0xFF426280
        ),
        RadioStation(
            id = "cn_cctv1_live",
            name = "CCTV-1 综合频道（伴音）",
            subtitle = "央视综合频道实时音频直播",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv1_2.m3u8",
            accentHexStart = 0xFF382020,
            accentHexEnd = 0xFF7A4141
        ),
        RadioStation(
            id = "cn_cri_hyhq",
            name = "CRI 中文环球广播",
            subtitle = "全球华语实时资讯、文化与音乐直播",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "http://sk.cri.cn/hyhq.m3u8",
            accentHexStart = 0xFF1F3033,
            accentHexEnd = 0xFF446C73
        ),

        // ==================== 人文故事 (故事FM / 历史 / 评书 / 读书) ====================
        RadioStation(
            id = "cn_storyfm",
            name = "故事FM",
            subtitle = "用你的声音讲述你的故事 · 中国声音纪录片",
            category = RadioCategory.CULTURE,
            streamUrl = "https://storyfm.cn/feed/episodes",
            isRssPodcast = true,
            accentHexStart = 0xFF33261E,
            accentHexEnd = 0xFF7D5942
        ),
        RadioStation(
            id = "cn_ajmide_story",
            name = "阿基米德故事广播",
            subtitle = "24 小时精彩悬疑、纪实与城市故事联播",
            category = RadioCategory.CULTURE,
            streamUrl = "https://lhttp.qtfm.cn/live/20500182/64k.mp3",
            accentHexStart = 0xFF282236,
            accentHexEnd = 0xFF5D4E80
        ),
        RadioStation(
            id = "cn_history_archive",
            name = "历史档案广播",
            subtitle = "风云往事、人物传记与历史解密实时播报",
            category = RadioCategory.CULTURE,
            streamUrl = "https://rscdn.ajmide.com/r_3179/nglive_3179.m3u8",
            accentHexStart = 0xFF2D2820,
            accentHexEnd = 0xFF6B5E49
        ),
        RadioStation(
            id = "cn_ah_storytelling",
            name = "安徽小说评书广播",
            subtitle = "经典长篇评书、有声小说全天陪伴",
            category = RadioCategory.CULTURE,
            streamUrl = "https://lhttp.qtfm.cn/live/1951/64k.mp3",
            accentHexStart = 0xFF38241C,
            accentHexEnd = 0xFF7D503E
        ),
        RadioStation(
            id = "cn_tingyun_pingshu",
            name = "听云评书台",
            subtitle = "单田芳、袁阔成等经典评书 24h 联播",
            category = RadioCategory.CULTURE,
            streamUrl = "https://m.tyradio.uk/typs.mp3",
            accentHexStart = 0xFF2E2622,
            accentHexEnd = 0xFF6E5A4F
        ),
        RadioStation(
            id = "cn_bafen",
            name = "梁文道 · 八分",
            subtitle = "文化随笔、阅读与世界观察深度音频",
            category = RadioCategory.CULTURE,
            streamUrl = "https://api.vistopia.com.cn/rss/program/11.xml",
            isRssPodcast = true,
            accentHexStart = 0xFF1F2B28,
            accentHexEnd = 0xFF47665E
        ),

        // ==================== 相声闲聊 (德云社 / 喜剧 / 脱口秀) ====================
        RadioStation(
            id = "cn_deyunshe",
            name = "德云社相声合集",
            subtitle = "24 小时经典相声专场 · 随时解压开怀",
            category = RadioCategory.COMEDY,
            streamUrl = "https://stream.zeno.fm/yqawwmweq8mtv",
            accentHexStart = 0xFF3D231C,
            accentHexEnd = 0xFF8A4E3D
        ),
        RadioStation(
            id = "cn_tingyun_xiangsheng",
            name = "听云相声台",
            subtitle = "南北经典相声小品全天候无缝连播",
            category = RadioCategory.COMEDY,
            streamUrl = "https://m.tyradio.uk/tyxs.mp3",
            accentHexStart = 0xFF2B2438,
            accentHexEnd = 0xFF665385
        ),
        RadioStation(
            id = "cn_danei",
            name = "大内密谈",
            subtitle = "国内头部音乐、电影与城市青年生活方式聊谈",
            category = RadioCategory.COMEDY,
            streamUrl = "https://www.ximalaya.com/album/203355.xml",
            isRssPodcast = true,
            accentHexStart = 0xFF33202A,
            accentHexEnd = 0xFF784760
        ),
        RadioStation(
            id = "cn_ritan",
            name = "日谈公园",
            subtitle = "轻松幽默的泛文化、旅行与美食对谈电台",
            category = RadioCategory.COMEDY,
            streamUrl = "https://www.ximalaya.com/album/5574153.xml",
            isRssPodcast = true,
            accentHexStart = 0xFF1F3026,
            accentHexEnd = 0xFF48735A
        ),

        // ==================== 助眠解压 (雨声 / 古典 / 深夜陪伴) ====================
        RadioStation(
            id = "cn_rain_ambient",
            name = "雨声轻音乐",
            subtitle = "细雨落窗与舒缓钢琴 · 专注学习与深度助眠",
            category = RadioCategory.SLEEP,
            streamUrl = "https://stream.zeno.fm/689zc32y4x8uv",
            accentHexStart = 0xFF14212E,
            accentHexEnd = 0xFF325270
        ),
        RadioStation(
            id = "cn_sh_classic947",
            name = "上海经典音乐 FM 94.7",
            subtitle = "全国唯一专业古典音乐频率 · 交响与钢琴",
            category = RadioCategory.SLEEP,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/267/64k.mp3",
            accentHexStart = 0xFF232533,
            accentHexEnd = 0xFF53587A
        ),
        RadioStation(
            id = "cn_50_classical",
            name = "50 首经典古典音乐",
            subtitle = "巴赫、莫扎特、肖邦精选纯音 24h 循环",
            category = RadioCategory.SLEEP,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/5022308/64k.mp3",
            accentHexStart = 0xFF2B2421,
            accentHexEnd = 0xFF69564E
        ),
        RadioStation(
            id = "cn_chengyi_night",
            name = "程一电台 · 深夜陪伴",
            subtitle = "温柔治愈系夜话与情感故事陪伴入眠",
            category = RadioCategory.SLEEP,
            streamUrl = "https://www.ximalaya.com/album/261506.xml",
            isRssPodcast = true,
            accentHexStart = 0xFF2E2233,
            accentHexEnd = 0xFF6D4E7A
        ),
        RadioStation(
            id = "sleep_somafm_drone",
            name = "Drone Zone · 极简纯音",
            subtitle = "SomaFM · 无广告太空氛围冥想声景",
            category = RadioCategory.SLEEP,
            streamUrl = "https://ice1.somafm.com/dronezone-128-mp3",
            regionLabel = "国际",
            accentHexStart = 0xFF141C2B,
            accentHexEnd = 0xFF354A69
        ),

        // ==================== 国际精选 (零广告高音质音乐 & 国际新闻) ====================
        RadioStation(
            id = "intl_bbc_world",
            name = "BBC World Service",
            subtitle = "英国广播公司 24 小时全球实时国际新闻",
            category = RadioCategory.GLOBAL,
            streamUrl = "https://stream.live.vc.bbcmedia.co.uk/bbc_world_service",
            regionLabel = "国际",
            accentHexStart = 0xFF3C191F,
            accentHexEnd = 0xFF7D2E3A
        ),
        RadioStation(
            id = "intl_npr_live",
            name = "NPR News Live",
            subtitle = "美国公共广播实时新闻与深度纪实",
            category = RadioCategory.GLOBAL,
            streamUrl = "https://npr-ice.streamguys1.com/live.mp3",
            regionLabel = "国际",
            accentHexStart = 0xFF1B273A,
            accentHexEnd = 0xFF425D85
        ),
        RadioStation(
            id = "intl_somafm_groovesalad",
            name = "SomaFM · Groove Salad",
            subtitle = "零广告经典氛围电子与 Chillout 直播",
            category = RadioCategory.GLOBAL,
            streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
            regionLabel = "国际",
            accentHexStart = 0xFF1D323A,
            accentHexEnd = 0xFF3E6975
        ),
        RadioStation(
            id = "intl_somafm_jazz",
            name = "SomaFM · Sonic Universe",
            subtitle = "零广告深夜现代爵士 24h 直播",
            category = RadioCategory.GLOBAL,
            streamUrl = "https://ice1.somafm.com/sonicuniverse-128-mp3",
            regionLabel = "国际",
            accentHexStart = 0xFF2B2233,
            accentHexEnd = 0xFF6B4B5E
        ),
        RadioStation(
            id = "intl_paradise_mellow",
            name = "Radio Paradise · Mellow",
            subtitle = "发烧友无广告温和精选音乐流",
            category = RadioCategory.GLOBAL,
            streamUrl = "https://stream.radioparadise.com/mellow-128",
            regionLabel = "国际",
            accentHexStart = 0xFF1E2D24,
            accentHexEnd = 0xFF4F755F
        )
    )
}
