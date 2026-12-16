package com.mk.music.data.radio

import com.mk.music.data.model.RadioCategory
import com.mk.music.data.model.RadioStation

/**
 * 125+ live-verified domestic Chinese FM broadcasts (central, provincial & major cities),
 * News & Finance live streams, Chinese AI/Tech podcasts, Chinese Music FM stations,
 * Storytelling/Opera/Culture channels, Crosstalk/Comedy shows, Sleep/Ambient streams,
 * and curated global picks.
 */
object BuiltInRadios {
    val stations: List<RadioStation> = listOf(
        // ==================== 置顶旗舰：MK 每日 AI 科技早报（双主播每日 07:30 自动更新） ====================
        RadioStation(
            id = "mk_ai_daily",
            name = "MK 每日 AI 科技早报",
            subtitle = "每日 07:30 · 林澈 & 苏晚双主播深度解读国内外大模型与 AI 前沿",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://xixmetnnxdayxbfyncyk.supabase.co/storage/v1/object/public/ai-daily-podcast/feed.xml",
            isRssPodcast = true,
            coverUrl = "https://xixmetnnxdayxbfyncyk.supabase.co/storage/v1/object/public/ai-daily-podcast/cover.jpg",
            regionLabel = "日更",
            subCategory = "科技商业",
            accentHexStart = 0xFF142238,
            accentHexEnd = 0xFF3E78A8
        ),
        // ==================== 国内FM (全国央广 / 央视伴音 / 20+ 省市交通与城市综合台) ====================
        RadioStation(
            id = "cn_bj_traffic",
            name = "北京交通广播 FM 103.9",
            subtitle = "一路畅通 · 实时路况、脱口秀与好歌伴行",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qingting.fm/live/336/64k.mp3",
            regionLabel = "北京",
            accentHexStart = 0xFF1E2B38,
            accentHexEnd = 0xFF426280
        ),
        RadioStation(
            id = "cn_cctv1_live",
            name = "CCTV-1 综合频道（伴音）",
            subtitle = "央视综合频道实时音频直播",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv1_2.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF382020,
            accentHexEnd = 0xFF7A4141
        ),
        RadioStation(
            id = "cn_cctv5_sports",
            name = "CCTV-5 体育频道（伴音）",
            subtitle = "央视体育赛事直播与体坛快讯实时听",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv5_2.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF1D2C3D,
            accentHexEnd = 0xFF426387
        ),
        RadioStation(
            id = "cn_cri_hyhq",
            name = "CRI 中文环球广播",
            subtitle = "全球华语实时资讯、文化与音乐直播",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "http://sk.cri.cn/hyhq.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF1F3033,
            accentHexEnd = 0xFF446C73
        ),
        RadioStation(
            id = "cn_dongfang_tv",
            name = "东方卫视（伴音）",
            subtitle = "上海东方卫视实时节目伴音直播",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/dongfang_2.m3u8",
            regionLabel = "上海",
            accentHexStart = 0xFF36222B,
            accentHexEnd = 0xFF784B5F
        ),
        RadioStation(
            id = "cn_sz_traffic1062",
            name = "深圳交通频率 FM 106.2",
            subtitle = "快乐1062 · 深圳实时交通与幽默脱口秀",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1272/64k.mp3",
            regionLabel = "深圳",
            accentHexStart = 0xFF1E3236,
            accentHexEnd = 0xFF437078
        ),
        RadioStation(
            id = "cn_sz_car942",
            name = "深圳私家车广播 FM 94.2",
            subtitle = "生活942 · 城市车生活与下班轻音乐",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1273/64k.mp3",
            regionLabel = "深圳",
            accentHexStart = 0xFF28263A,
            accentHexEnd = 0xFF5B5682
        ),
        RadioStation(
            id = "cn_gz_traffic1061",
            name = "广州交通电台 FM 106.1",
            subtitle = "花城实时路况、粤语脱口秀与行车音乐",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/4955/64k.mp3",
            regionLabel = "广州",
            accentHexStart = 0xFF33261F,
            accentHexEnd = 0xFF735645
        ),
        RadioStation(
            id = "cn_gd_yc1052",
            name = "羊城交通台 FM 105.2",
            subtitle = "广东全省高速路况与大湾区出行指南",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1262/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF213328,
            accentHexEnd = 0xFF497058
        ),
        RadioStation(
            id = "cn_gd_nanfang936",
            name = "广东南方生活广播 FM 93.6",
            subtitle = "粤曲、健康养生与广府悠闲慢生活",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/468/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF2E2920,
            accentHexEnd = 0xFF695E49
        ),
        RadioStation(
            id = "cn_zj_traffic93",
            name = "浙江交通之声 FM 93.0",
            subtitle = "FM93 · 浙江第一应急交通与民生广播",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/4522/64k.mp3",
            regionLabel = "浙江",
            accentHexStart = 0xFF1F2B3B,
            accentHexEnd = 0xFF456082
        ),
        RadioStation(
            id = "cn_hz_traffic918",
            name = "杭州交通91.8",
            subtitle = "我的汽车有话说 · 杭城超人气交通台",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1133/64k.mp3",
            regionLabel = "杭州",
            accentHexStart = 0xFF22332F,
            accentHexEnd = 0xFF4A7067
        ),
        RadioStation(
            id = "cn_sc_traffic1017",
            name = "四川交通广播 FM 101.7",
            subtitle = "巴蜀路况播报、川味脱口秀与沿途好歌",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/4886/64k.mp3",
            regionLabel = "四川",
            accentHexStart = 0xFF382422,
            accentHexEnd = 0xFF7A4E4A
        ),
        RadioStation(
            id = "cn_cq_traffic955",
            name = "重庆交通广播 FM 95.5",
            subtitle = "山城实时交通、麻辣脱口秀与江湖味",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1500/64k.mp3",
            regionLabel = "重庆",
            accentHexStart = 0xFF362229,
            accentHexEnd = 0xFF784B5B
        ),
        RadioStation(
            id = "cn_wh_traffic896",
            name = "武汉交通广播 FM 89.6",
            subtitle = "江城实时交通播报与幽默城市聊谈",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1296/64k.mp3",
            regionLabel = "武汉",
            accentHexStart = 0xFF1F2D3A,
            accentHexEnd = 0xFF456582
        ),
        RadioStation(
            id = "cn_hn_traffic918",
            name = "湖南交通频道 FM 91.8",
            subtitle = "三湘四水实时路况与湘味欢乐直播",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/4979/64k.mp3",
            regionLabel = "湖南",
            accentHexStart = 0xFF332620,
            accentHexEnd = 0xFF755748
        ),
        RadioStation(
            id = "cn_fj_traffic1007",
            name = "福建交通广播 FM 100.7",
            subtitle = "八闽实时应急交通与闽都出行服务",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1739/64k.mp3",
            regionLabel = "福建",
            accentHexStart = 0xFF1E3036,
            accentHexEnd = 0xFF416975
        ),
        RadioStation(
            id = "cn_hlj_traffic998",
            name = "黑龙江交通广播 FM 99.8",
            subtitle = "龙广交通台 · 冰城出行与东北爽朗聊谈",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/4969/64k.mp3",
            regionLabel = "黑龙江",
            accentHexStart = 0xFF21283B,
            accentHexEnd = 0xFF4B5B85
        ),
        RadioStation(
            id = "cn_hebei_traffic992",
            name = "河北交通广播 FM 99.2",
            subtitle = "992大家帮 · 燕赵高速路况与民生互助",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1646/64k.mp3",
            regionLabel = "河北",
            accentHexStart = 0xFF2E2720,
            accentHexEnd = 0xFF695948
        ),
        RadioStation(
            id = "cn_ah_traffic908",
            name = "安徽交通广播 FM 90.8",
            subtitle = "908新媒体 · 江淮高速交通与民生热线",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1947/64k.mp3",
            regionLabel = "安徽",
            accentHexStart = 0xFF253028,
            accentHexEnd = 0xFF536E5B
        ),
        RadioStation(
            id = "cn_yn_traffic918",
            name = "云南交通之声 FM 91.8",
            subtitle = "七彩云南自驾路况与彩云之南好歌",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1929/64k.mp3",
            regionLabel = "云南",
            accentHexStart = 0xFF1E332E,
            accentHexEnd = 0xFF427367
        ),
        RadioStation(
            id = "cn_gx_traffic1003",
            name = "广西交通台 FM 100.3",
            subtitle = "八桂出行指南与邕城生活直播",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1753/64k.mp3",
            regionLabel = "广西",
            accentHexStart = 0xFF233038,
            accentHexEnd = 0xFF4E6B7D
        ),
        RadioStation(
            id = "cn_jx_traffic1054",
            name = "江西交通广播 FM 105.4",
            subtitle = "赣鄱路况播报与实时出行互助",
            category = RadioCategory.DOMESTIC_FM,
            streamUrl = "https://lhttp.qtfm.cn/live/1804/64k.mp3",
            regionLabel = "江西",
            accentHexStart = 0xFF2D2536,
            accentHexEnd = 0xFF635278
        ),

        // ==================== 新闻资讯 (国内新闻财经直播 + 头部中文商业新闻播客) ====================
        RadioStation(
            id = "cn_sheng_espresso",
            name = "声动早咖啡",
            subtitle = "每日中文商业与最新科技资讯早报",
            category = RadioCategory.NEWS,
            streamUrl = "https://www.ximalaya.com/album/51076156.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF3D281D,
            accentHexEnd = 0xFF8C5A3C
        ),
        RadioStation(
            id = "cn_cnr1_zgzs",
            name = "CNR-1 中国之声",
            subtitle = "中央广播电视总台 · 全国权威实时新闻直播",
            category = RadioCategory.NEWS,
            streamUrl = "https://ngcdn001.cnr.cn/live/zgzs/index.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF421C22,
            accentHexEnd = 0xFF87353F
        ),
        RadioStation(
            id = "cn_cnr2_jjzs",
            name = "CNR-2 经济之声",
            subtitle = "中央广播电视总台 · 财经资讯与市场观察",
            category = RadioCategory.NEWS,
            streamUrl = "https://ngcdn002.cnr.cn/live/jjzs/index.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF2B281E,
            accentHexEnd = 0xFF665E44
        ),
        RadioStation(
            id = "cn_cctv13_news",
            name = "CCTV-13 新闻频道（伴音）",
            subtitle = "央视 24 小时滚动国内外最新热点新闻",
            category = RadioCategory.NEWS,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv13_2.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF1D2940,
            accentHexEnd = 0xFF3D5987
        ),
        RadioStation(
            id = "cn_replay_news_zh",
            name = "中文 5 分钟快讯台",
            subtitle = "每 5 分钟滚动播报最新中文要闻与时讯",
            category = RadioCategory.NEWS,
            streamUrl = "https://replaynewszh.ice.infomaniak.ch/replaynewszh-128.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF28243D,
            accentHexEnd = 0xFF5D528C
        ),
        RadioStation(
            id = "cn_cri_905",
            name = "环球资讯广播 FM 90.5",
            subtitle = "北京 · 全球财经与国际热点实时追踪",
            category = RadioCategory.NEWS,
            streamUrl = "http://sk.cri.cn/905.m3u8",
            regionLabel = "北京",
            accentHexStart = 0xFF18313D,
            accentHexEnd = 0xFF386B82
        ),
        RadioStation(
            id = "cn_yicai_finance",
            name = "第一财经广播",
            subtitle = "上海 · 实时股市、宏观经济与商业资讯",
            category = RadioCategory.NEWS,
            streamUrl = "http://lhttp.qingting.fm/live/276/64k.mp3",
            regionLabel = "上海",
            accentHexStart = 0xFF2B2B1E,
            accentHexEnd = 0xFF6B643D
        ),
        RadioStation(
            id = "cn_cctv2_finance",
            name = "CCTV-2 财经频道（伴音）",
            subtitle = "央视财经实时报道与深度市场解析",
            category = RadioCategory.NEWS,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv2_2.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF1E332B,
            accentHexEnd = 0xFF427360
        ),
        RadioStation(
            id = "cn_bj_news",
            name = "北京新闻广播 FM 94.5",
            subtitle = "首都实时政务、民生与热点资讯",
            category = RadioCategory.NEWS,
            streamUrl = "https://lhttp.qtfm.cn/live/339/64k.mp3",
            regionLabel = "北京",
            accentHexStart = 0xFF332329,
            accentHexEnd = 0xFF704857
        ),
        RadioStation(
            id = "cn_sh_news",
            name = "上海新闻广播 FM 93.4",
            subtitle = "长三角实时新闻、城市资讯与深度评论",
            category = RadioCategory.NEWS,
            streamUrl = "http://lhttp.qingting.fm/live/270/64k.mp3",
            regionLabel = "上海",
            accentHexStart = 0xFF1E2D3D,
            accentHexEnd = 0xFF456482
        ),
        RadioStation(
            id = "cn_gd_zhujiang",
            name = "广东珠江经济台",
            subtitle = "大湾区实时经济资讯与民生广播",
            category = RadioCategory.NEWS,
            streamUrl = "https://lhttp.qtfm.cn/live/1259/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF263324,
            accentHexEnd = 0xFF54734E
        ),
        RadioStation(
            id = "cn_gd_stock953",
            name = "广东股市广播 FM 95.3",
            subtitle = "盘中实时解盘、财经快讯与投资观察",
            category = RadioCategory.NEWS,
            streamUrl = "https://lhttp.qtfm.cn/live/4847/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF36271E,
            accentHexEnd = 0xFF785742
        ),
        RadioStation(
            id = "cn_gd_news914",
            name = "广东新闻广播 FM 91.4",
            subtitle = "南粤权威时政民生与大湾区热点追踪",
            category = RadioCategory.NEWS,
            streamUrl = "https://lhttp.qtfm.cn/live/1254/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF202B38,
            accentHexEnd = 0xFF465E7A
        ),
        RadioStation(
            id = "cn_js_news937",
            name = "江苏新闻广播 FM 93.7",
            subtitle = "江苏政风热线与全天候新闻直播",
            category = RadioCategory.NEWS,
            streamUrl = "http://lzlive.vojs.cn/5Fo8mMX/92/live.m3u8",
            regionLabel = "江苏",
            accentHexStart = 0xFF242D3B,
            accentHexEnd = 0xFF4F6482
        ),
        RadioStation(
            id = "cn_zj_voice880",
            name = "浙江之声 FM 88.0",
            subtitle = "浙江广电集团旗舰综合新闻频率",
            category = RadioCategory.NEWS,
            streamUrl = "https://lhttp.qtfm.cn/live/4518/64k.mp3",
            regionLabel = "浙江",
            accentHexStart = 0xFF223236,
            accentHexEnd = 0xFF4A6D75
        ),
        RadioStation(
            id = "cn_ifeng_news",
            name = "凤凰卫视资讯台（伴音）",
            subtitle = "全天候华人视角国际新闻实时播报",
            category = RadioCategory.NEWS,
            streamUrl = "http://playtv-live.ifeng.com/live/06OLEGEGM4G_audio.m3u8",
            regionLabel = "港澳",
            accentHexStart = 0xFF38241C,
            accentHexEnd = 0xFF7D503E
        ),
        RadioStation(
            id = "cn_rthk1",
            name = "香港电台第一台 RTHK 1",
            subtitle = "粤语实时新闻、时事评论与香港财经",
            category = RadioCategory.NEWS,
            streamUrl = "http://stm.rthk.hk/radio1",
            regionLabel = "香港",
            accentHexStart = 0xFF2B2233,
            accentHexEnd = 0xFF614C73
        ),
        RadioStation(
            id = "cn_ajmide_news",
            name = "新闻听天下",
            subtitle = "全天候热点快报与深度资讯音频流",
            category = RadioCategory.NEWS,
            streamUrl = "https://rscdn.ajmide.com/r_3067/nglive_3067.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF242B38,
            accentHexEnd = 0xFF4E5E7A
        ),
        RadioStation(
            id = "cn_ajmide_military",
            name = "军事新闻广播",
            subtitle = "国防动态、军情纵览与历史战史音频流",
            category = RadioCategory.NEWS,
            streamUrl = "https://rscdn.ajmide.com/r_3124/nglive_3124.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF232E24,
            accentHexEnd = 0xFF4C634E
        ),
        RadioStation(
            id = "cn_intl_news_qt",
            name = "国际新闻联播台",
            subtitle = "全球热点速递与国际时事音频直播",
            category = RadioCategory.NEWS,
            streamUrl = "https://lhttp.qtfm.cn/live/20500172/64k.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF1F2A38,
            accentHexEnd = 0xFF465F7D
        ),
        RadioStation(
            id = "cn_cctv4_intl",
            name = "CCTV-4 中文国际（伴音）",
            subtitle = "全球华人新闻与今日关注实时伴音",
            category = RadioCategory.NEWS,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv4_2.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF362222,
            accentHexEnd = 0xFF754747
        ),
        RadioStation(
            id = "cn_latetalk",
            name = "晚点聊 LateTalk",
            subtitle = "晚点 LatePost · 国内商业科技一线深度访谈",
            category = RadioCategory.NEWS,
            streamUrl = "https://feeds.fireside.fm/latetalk/rss",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF252838,
            accentHexEnd = 0xFF565E85
        ),
        RadioStation(
            id = "cn_shengdongjixi",
            name = "声东击西",
            subtitle = "声动活泼 · 全球商业、社会议题与趋势对谈",
            category = RadioCategory.NEWS,
            streamUrl = "https://feeds.fireside.fm/shengdongjixi/rss",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF2C2336,
            accentHexEnd = 0xFF66517D
        ),
        RadioStation(
            id = "cn_justbusiness",
            name = "商业就是这样",
            subtitle = "第一财经 · 通俗拆解身边的商业逻辑",
            category = RadioCategory.NEWS,
            streamUrl = "https://www.ximalaya.com/album/46587439.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF33291E,
            accentHexEnd = 0xFF755D43
        ),

        // ==================== AI 科技 (中文 AI / 硅谷 / 极客 / 游戏科技播客) ====================
        RadioStation(
            id = "ai_sv101",
            name = "硅谷101",
            subtitle = "中文前沿 AI 浪潮、大模型与硅谷深度访谈",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://feeds.fireside.fm/sv101/rss",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF1A2238,
            accentHexEnd = 0xFF46558A
        ),
        RadioStation(
            id = "ai_guiguzaozhidao",
            name = "科技早知道",
            subtitle = "声动活泼 · 硅谷与国内 AI 商业科技一线",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://feeds.fireside.fm/guiguzaozhidao/rss",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF1E2D3D,
            accentHexEnd = 0xFF486A8C
        ),
        RadioStation(
            id = "ai_alchemy",
            name = "AI炼金术",
            subtitle = "国内热门 AI 应用落地、模型趋势与一线对话",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://www.ximalaya.com/album/74194808.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF212B3D,
            accentHexEnd = 0xFF4E658F
        ),
        RadioStation(
            id = "ai_pythonhunter",
            name = "捕蛇者说",
            subtitle = "中文硬核 AI 开发、Python 与前沿技术对话",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://pythonhunter.org/episodes/feed.xml",
            isRssPodcast = true,
            regionLabel = "全国",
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
            regionLabel = "全国",
            accentHexStart = 0xFF251E36,
            accentHexEnd = 0xFF5D4687
        ),
        RadioStation(
            id = "ai_gcores",
            name = "机核 GADIO",
            subtitle = "国内超高人气游戏、硬核文化与前沿科技电台",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://alioss.gcores.com/feeds/apple_podcast_v1.xml",
            isRssPodcast = true,
            regionLabel = "北京",
            accentHexStart = 0xFF332024,
            accentHexEnd = 0xFF7A4852
        ),
        RadioStation(
            id = "ai_jinjinledao",
            name = "津津乐道",
            subtitle = "老牌中文科技、数码硬件与互联网生活杂谈",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://feeds.jjldbk.com/all.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF213038,
            accentHexEnd = 0xFF4C6E80
        ),
        RadioStation(
            id = "ai_fengyan",
            name = "枫言枫语",
            subtitle = "中文独立开发、产品思考与 AI 工具实战",
            category = RadioCategory.AI_TECH,
            streamUrl = "https://justinyan.me/feed/podcast",
            isRssPodcast = true,
            regionLabel = "全国",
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
            regionLabel = "国际",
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
            regionLabel = "国际",
            accentHexStart = 0xFF1A2F38,
            accentHexEnd = 0xFF3E6F82
        ),

        // ==================== 华语音乐 (全国央广 + 各地热门音乐 FM 直播) ====================
        RadioStation(
            id = "cn_cnr3_music",
            name = "CNR-3 音乐之声",
            subtitle = "中央广播电视总台 · 华语流行金曲 24h 直播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://ngcdn001.cnr.cn/live/yyzs/index.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF361F2E,
            accentHexEnd = 0xFF7A4465
        ),
        RadioStation(
            id = "cn_sh_donggan101",
            name = "上海动感101 FM 101.7",
            subtitle = "华语流行榜与东方风云榜旗舰音乐台",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qingting.fm/live/274/64k.mp3",
            regionLabel = "上海",
            accentHexStart = 0xFF29213D,
            accentHexEnd = 0xFF614991
        ),
        RadioStation(
            id = "cn_sh_kfm981",
            name = "上海流行音乐 KFM 98.1",
            subtitle = "魔都都市潮流欧美与时尚音乐频率",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/20067/64k.mp3",
            regionLabel = "上海",
            accentHexStart = 0xFF22283B,
            accentHexEnd = 0xFF4F5D87
        ),
        RadioStation(
            id = "cn_bj_music974",
            name = "北京音乐广播 FM 97.4",
            subtitle = "中国歌曲排行榜 · 全天候流行音乐直播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/332/64k.mp3",
            regionLabel = "北京",
            accentHexStart = 0xFF1F2D3A,
            accentHexEnd = 0xFF476985
        ),
        RadioStation(
            id = "cn_fm891_hd",
            name = "891 线上音乐台（192k 高清）",
            subtitle = "高码率 AAC 无损质感 · 华语与欧美精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://live.fm891.net/192k.aac",
            regionLabel = "全国",
            accentHexStart = 0xFF1B3330,
            accentHexEnd = 0xFF3D756D
        ),
        RadioStation(
            id = "cn_gd_music",
            name = "广东音乐之声",
            subtitle = "粤语金曲与华语新歌 · 岭南人气音乐台",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1260/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF38291E,
            accentHexEnd = 0xFF7D5A3F
        ),
        RadioStation(
            id = "cn_gd_city1036",
            name = "广东城市之声 FM 103.6",
            subtitle = "粤语新歌流行榜与大湾区潮流音乐",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/469/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF30242E,
            accentHexEnd = 0xFF6E5069
        ),
        RadioStation(
            id = "cn_sz_feiyang971",
            name = "深圳飞扬971音乐台 FM 97.1",
            subtitle = "大湾区高人气流行金曲与城市音乐榜单",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1271/64k.mp3",
            regionLabel = "深圳",
            accentHexStart = 0xFF1F2F38,
            accentHexEnd = 0xFF466C80
        ),
        RadioStation(
            id = "cn_gz_jinqu1027",
            name = "广州金曲音乐广播 FM 102.7",
            subtitle = "经典粤语怀旧金曲与岭南音乐记忆",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/4956/64k.mp3",
            regionLabel = "广州",
            accentHexStart = 0xFF382622,
            accentHexEnd = 0xFF7D534A
        ),
        RadioStation(
            id = "cn_sh_1037",
            name = "上海经典金曲 FM 103.7",
            subtitle = "Love Radio · 浪漫经典与都市流行",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/273/64k.mp3",
            regionLabel = "上海",
            accentHexStart = 0xFF3B222A,
            accentHexEnd = 0xFF854B5E
        ),
        RadioStation(
            id = "cn_zj_dongting968",
            name = "浙江音乐调频 动听968",
            subtitle = "动听968 · 华语品质好音乐一直在路上",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/4866/64k.mp3",
            regionLabel = "浙江",
            accentHexStart = 0xFF1F302D,
            accentHexEnd = 0xFF466E66
        ),
        RadioStation(
            id = "cn_js_music897",
            name = "江苏音乐广播 FM 89.7",
            subtitle = "Play FM 89.7 · 华语与热门流行好歌全天候",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/4936/64k.mp3",
            regionLabel = "江苏",
            accentHexStart = 0xFF282238,
            accentHexEnd = 0xFF5B4D80
        ),
        RadioStation(
            id = "cn_nj_music1058",
            name = "南京音乐广播 FM 105.8",
            subtitle = "金陵城市音乐电台与华语热门单曲",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/4963/64k.mp3",
            regionLabel = "南京",
            accentHexStart = 0xFF242E38,
            accentHexEnd = 0xFF516880
        ),
        RadioStation(
            id = "cn_cd_city1026",
            name = "四川城市之音 FM 102.6",
            subtitle = "西部超高口碑潮流流行音乐台",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1111/64k.mp3",
            regionLabel = "成都",
            accentHexStart = 0xFF332424,
            accentHexEnd = 0xFF734E4E
        ),
        RadioStation(
            id = "cn_cq_music881",
            name = "重庆音乐广播 FM 88.1",
            subtitle = "山城人气流行乐与夜间情感好歌",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/647/64k.mp3",
            regionLabel = "重庆",
            accentHexStart = 0xFF2D2336,
            accentHexEnd = 0xFF664E7A
        ),
        RadioStation(
            id = "cn_xa_music931",
            name = "西安音乐广播 FM 93.1",
            subtitle = "古都青春音乐频道与摇滚民谣精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1611/64k.mp3",
            regionLabel = "西安",
            accentHexStart = 0xFF362A1F,
            accentHexEnd = 0xFF785E45
        ),
        RadioStation(
            id = "cn_sn_music988",
            name = "陕西音乐广播 FM 98.8",
            subtitle = "988陕西音乐 · 热门华语流行与民谣",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/4873/64k.mp3",
            regionLabel = "陕西",
            accentHexStart = 0xFF262D38,
            accentHexEnd = 0xFF566680
        ),
        RadioStation(
            id = "cn_fj_music913",
            name = "福建音乐广播 FM 91.3",
            subtitle = "汽车音乐调频 · 华语流行与闽南金曲",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/4875/64k.mp3",
            regionLabel = "福建",
            accentHexStart = 0xFF1E3236,
            accentHexEnd = 0xFF426E78
        ),
        RadioStation(
            id = "cn_xm_music909",
            name = "厦门音乐广播 FM 90.9",
            subtitle = "鹭岛海风里的文艺流行与轻摇滚",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1742/64k.mp3",
            regionLabel = "厦门",
            accentHexStart = 0xFF1F302A,
            accentHexEnd = 0xFF476E60
        ),
        RadioStation(
            id = "cn_qd_music915",
            name = "青岛音乐体育广播 FM 91.5",
            subtitle = "海滨城市潮流音乐与轻松都市资讯",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1677/64k.mp3",
            regionLabel = "青岛",
            accentHexStart = 0xFF1E2B3B,
            accentHexEnd = 0xFF456385
        ),
        RadioStation(
            id = "cn_hebei_music1024",
            name = "河北音乐广播 FM 102.4",
            subtitle = "燕赵都市流行金曲与新歌榜单",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1649/64k.mp3",
            regionLabel = "河北",
            accentHexStart = 0xFF2E2633,
            accentHexEnd = 0xFF695575
        ),
        RadioStation(
            id = "cn_ah_music895",
            name = "安徽音乐广播 FM 89.5",
            subtitle = "江淮好声音与全天候经典流行音乐",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/1949/64k.mp3",
            regionLabel = "安徽",
            accentHexStart = 0xFF23302B,
            accentHexEnd = 0xFF4E6B60
        ),
        RadioStation(
            id = "cn_ah_nostalgia",
            name = "怀旧音乐广播（安徽）",
            subtitle = "80/90年代经典老歌 24 小时精选循环",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://live.ximalaya.com/radio-first-page-app/live/2629/64.m3u8",
            regionLabel = "安徽",
            accentHexStart = 0xFF362820,
            accentHexEnd = 0xFF785947
        ),
        RadioStation(
            id = "cn_80s_music",
            name = "80后音悦台",
            subtitle = "一代人的青春金曲与怀旧华语精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://live.ximalaya.com/radio-first-page-app/live/2684/64.m3u8?transcode=ts",
            regionLabel = "全国",
            accentHexStart = 0xFF2C2338,
            accentHexEnd = 0xFF655080
        ),
        RadioStation(
            id = "cn_cctv15_music",
            name = "CCTV-15 音乐频道（伴音）",
            subtitle = "央视民乐、交响与经典演唱会实时伴音",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv15_2.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF33202A,
            accentHexEnd = 0xFF75475E
        ),
        RadioStation(
            id = "cn_rthk2",
            name = "香港电台第二台 RTHK 2",
            subtitle = "经典港乐、粤语新歌与香港青年流行台",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "http://stm.rthk.hk/radio2",
            regionLabel = "香港",
            accentHexStart = 0xFF212C3B,
            accentHexEnd = 0xFF4B6485
        ),
        RadioStation(
            id = "cn_asiafm_pop",
            name = "AsiaFM 亚洲音乐台",
            subtitle = "24 小时热歌联播 · 华语日韩流行精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://live.xmcdn.com/live/764/64.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF1D243B,
            accentHexEnd = 0xFF48578A
        ),
        RadioStation(
            id = "cn_asiafm_classic",
            name = "AsiaFM 亚洲经典台",
            subtitle = "港台华语怀旧金曲 24 小时精选连播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qingting.fm/live/5021912/64k.mp3",
            regionLabel = "港澳",
            accentHexStart = 0xFF36242C,
            accentHexEnd = 0xFF784E61
        ),
        RadioStation(
            id = "cn_asiafm_canto",
            name = "AsiaFM 亚洲粤语台",
            subtitle = "纯正粤语经典与广东歌 24h 直播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "http://yyt.asiafm.net:8000/asiafm",
            regionLabel = "港澳",
            accentHexStart = 0xFF2D2520,
            accentHexEnd = 0xFF695548
        ),
        RadioStation(
            id = "cn_dongting_live",
            name = "动听音乐台",
            subtitle = "全天不间断华语热歌与清新都市流行",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/5022107/64k.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF1E3033,
            accentHexEnd = 0xFF456D73
        ),
        RadioStation(
            id = "cn_huaiji_music",
            name = "怀集音乐之声",
            subtitle = "广东高人气华语与粤语流行音乐直播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qingting.fm/live/4804/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF21323A,
            accentHexEnd = 0xFF4B7182
        ),
        RadioStation(
            id = "cn_js_classicpop",
            name = "江苏经典流行音乐广播",
            subtitle = "怀旧金曲与时代经典流行精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/4938/64k.mp3",
            regionLabel = "江苏",
            accentHexStart = 0xFF2E271E,
            accentHexEnd = 0xFF6B5942
        ),
        RadioStation(
            id = "cn_qingchen_music",
            name = "清晨音乐台",
            subtitle = "轻快舒缓华语流行 · 开启好心情",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qingting.fm/live/4915/64k.mp3",
            regionLabel = "广西",
            accentHexStart = 0xFF1E332C,
            accentHexEnd = 0xFF467867
        ),
        RadioStation(
            id = "cn_liangguang_oldies",
            name = "两广之声音乐台",
            subtitle = "经典港乐、粤语金曲与怀旧老歌",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://lhttp.qtfm.cn/live/20500149/64k.mp3",
            regionLabel = "广东",
            accentHexStart = 0xFF33262C,
            accentHexEnd = 0xFF755263
        ),
        RadioStation(
            id = "cn_hn_tianlai",
            name = "天籁之音 · 经典正流行",
            subtitle = "河南广电 · 全天高质量华语流行精选",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "http://play-radio-stream3.hndt.com/now/WUBA5hW2/chunklist.m3u8",
            regionLabel = "河南",
            accentHexStart = 0xFF242C3D,
            accentHexEnd = 0xFF516387
        ),
        RadioStation(
            id = "cn_hn_folkblues",
            name = "民谣 · 蓝调电台",
            subtitle = "河南广电 · 吉他民谣、城市蓝调与慢时光",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "http://stream3.hndt.com/now/XWfN89gh/playlist.m3u8",
            regionLabel = "河南",
            accentHexStart = 0xFF2B241E,
            accentHexEnd = 0xFF665647
        ),
        RadioStation(
            id = "cn_tingyun_music",
            name = "听云音乐台",
            subtitle = "精选高口碑华语金曲与民谣直播",
            category = RadioCategory.CN_MUSIC,
            streamUrl = "https://m.tyradio.uk/radio.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF202E38,
            accentHexEnd = 0xFF4A6980
        ),

        // ==================== 人文故事 (故事 / 历史 / 评书 / 戏曲 / 深度人文播客) ====================
        RadioStation(
            id = "cn_storyfm",
            name = "故事FM",
            subtitle = "用你的声音讲述你的故事 · 中国声音纪录片",
            category = RadioCategory.CULTURE,
            streamUrl = "https://storyfm.cn/feed/episodes",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF33261E,
            accentHexEnd = 0xFF7D5942
        ),
        RadioStation(
            id = "cn_wenhuayouxian",
            name = "文化有限",
            subtitle = "每周一本好书、一部好电影的轻松人文对谈",
            category = RadioCategory.CULTURE,
            streamUrl = "https://s1.proxy.wavpub.com/weknownothing.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF242E2B,
            accentHexEnd = 0xFF536B64
        ),
        RadioStation(
            id = "cn_zonghengsihai",
            name = "纵横四海",
            subtitle = "深度精读非虚构好书、心理学与认知思维模型",
            category = RadioCategory.CULTURE,
            streamUrl = "https://www.ximalaya.com/album/67531569.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF1F2A3B,
            accentHexEnd = 0xFF496287
        ),
        RadioStation(
            id = "cn_dongqiangxidiao",
            name = "东腔西调",
            subtitle = "大观天下志 · 历史、建筑与城市风物趣谈",
            category = RadioCategory.CULTURE,
            streamUrl = "https://www.ximalaya.com/album/41153937.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF332722,
            accentHexEnd = 0xFF73574C
        ),
        RadioStation(
            id = "cn_stovol",
            name = "随机波动",
            subtitle = "文化评论、阅读观察与时代记录深度对谈",
            category = RadioCategory.CULTURE,
            streamUrl = "https://feeds.fireside.fm/stovol/rss",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF2C2236,
            accentHexEnd = 0xFF664F7D
        ),
        RadioStation(
            id = "cn_bafen",
            name = "梁文道 · 八分",
            subtitle = "文化随笔、阅读与世界观察深度音频",
            category = RadioCategory.CULTURE,
            streamUrl = "https://api.vistopia.com.cn/rss/program/11.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF1F2B28,
            accentHexEnd = 0xFF47665E
        ),
        RadioStation(
            id = "cn_sh_story1072",
            name = "上海故事广播 FM 107.2",
            subtitle = "悬疑推理、评书传奇与海派有声故事直播",
            category = RadioCategory.CULTURE,
            streamUrl = "https://lhttp.qtfm.cn/live/269/64k.mp3",
            regionLabel = "上海",
            accentHexStart = 0xFF262338,
            accentHexEnd = 0xFF564F80
        ),
        RadioStation(
            id = "cn_js_literature914",
            name = "江苏文艺广播 FM 91.4",
            subtitle = "江南文脉、戏曲评弹与都市文艺慢生活",
            category = RadioCategory.CULTURE,
            streamUrl = "https://lhttp.qtfm.cn/live/4937/64k.mp3",
            regionLabel = "江苏",
            accentHexStart = 0xFF20302C,
            accentHexEnd = 0xFF496E65
        ),
        RadioStation(
            id = "cn_sc_literature900",
            name = "四川文艺广播 FM 90.0",
            subtitle = "天府之国文艺漫谈与长篇有声听书",
            category = RadioCategory.CULTURE,
            streamUrl = "https://lhttp.qtfm.cn/live/4885/64k.mp3",
            regionLabel = "四川",
            accentHexStart = 0xFF332620,
            accentHexEnd = 0xFF735547
        ),
        RadioStation(
            id = "cn_hn_opera976",
            name = "河南戏曲广播 FM 97.6",
            subtitle = "豫剧、曲剧、越调梨园名家名段全天听",
            category = RadioCategory.CULTURE,
            streamUrl = "https://stream.hndt.com/live/yule/playlist.m3u8",
            regionLabel = "河南",
            accentHexStart = 0xFF3B2125,
            accentHexEnd = 0xFF824952
        ),
        RadioStation(
            id = "cn_cctv8_drama",
            name = "CCTV-8 电视剧频道（伴音）",
            subtitle = "央视热播好剧同步听 · 闭眼追剧陪伴",
            category = RadioCategory.CULTURE,
            streamUrl = "https://piccpndali.v.myalicdn.com/audio/cctv8_2.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF2B2436,
            accentHexEnd = 0xFF61517A
        ),
        RadioStation(
            id = "cn_ajmide_story",
            name = "阿基米德故事广播",
            subtitle = "24 小时精彩悬疑、纪实与城市故事联播",
            category = RadioCategory.CULTURE,
            streamUrl = "https://lhttp.qtfm.cn/live/20500182/64k.mp3",
            regionLabel = "上海",
            accentHexStart = 0xFF282236,
            accentHexEnd = 0xFF5D4E80
        ),
        RadioStation(
            id = "cn_history_archive",
            name = "历史档案广播",
            subtitle = "风云往事、人物传记与历史解密实时播报",
            category = RadioCategory.CULTURE,
            streamUrl = "https://rscdn.ajmide.com/r_3179/nglive_3179.m3u8",
            regionLabel = "全国",
            accentHexStart = 0xFF2D2820,
            accentHexEnd = 0xFF6B5E49
        ),
        RadioStation(
            id = "cn_ah_storytelling",
            name = "安徽小说评书广播",
            subtitle = "经典长篇评书、有声小说全天陪伴",
            category = RadioCategory.CULTURE,
            streamUrl = "https://lhttp.qtfm.cn/live/1951/64k.mp3",
            regionLabel = "安徽",
            accentHexStart = 0xFF38241C,
            accentHexEnd = 0xFF7D503E
        ),
        RadioStation(
            id = "cn_tingyun_pingshu",
            name = "听云评书台",
            subtitle = "单田芳、袁阔成等经典评书 24h 联播",
            category = RadioCategory.CULTURE,
            streamUrl = "https://m.tyradio.uk/typs.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF2E2622,
            accentHexEnd = 0xFF6E5A4F
        ),

        // ==================== 相声闲聊 (相声专场 / 单立人脱口秀 / 爆笑唠嗑) ====================
        RadioStation(
            id = "cn_tj_xiangsheng921",
            name = "天津相声广播 FM 92.1",
            subtitle = "中国唯一专业相声广播 · 津门曲艺大本营",
            category = RadioCategory.COMEDY,
            streamUrl = "https://lhttp.qtfm.cn/live/20003/64k.mp3",
            regionLabel = "天津",
            accentHexStart = 0xFF3B241E,
            accentHexEnd = 0xFF825042
        ),
        RadioStation(
            id = "cn_bj_wenyi876",
            name = "BRTV 北京文艺广播 FM 87.6",
            subtitle = "相声、娱乐脱口秀与京味欢乐直播",
            category = RadioCategory.COMEDY,
            streamUrl = "https://brtv-radiolive.rbc.cn/alive/fm876.m3u8",
            regionLabel = "北京",
            accentHexStart = 0xFF2E2238,
            accentHexEnd = 0xFF694E80
        ),
        RadioStation(
            id = "cn_deyunshe",
            name = "德云社相声合集",
            subtitle = "24 小时经典相声专场 · 随时解压开怀",
            category = RadioCategory.COMEDY,
            streamUrl = "https://stream.zeno.fm/yqawwmweq8mtv",
            regionLabel = "全国",
            accentHexStart = 0xFF3D231C,
            accentHexEnd = 0xFF8A4E3D
        ),
        RadioStation(
            id = "cn_tingyun_xiangsheng",
            name = "听云相声台",
            subtitle = "南北经典相声小品全天候无缝连播",
            category = RadioCategory.COMEDY,
            streamUrl = "https://m.tyradio.uk/tyxs.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF2B2438,
            accentHexEnd = 0xFF665385
        ),
        RadioStation(
            id = "cn_xxlth",
            name = "谐星聊天会",
            subtitle = "单立人喜剧 · 现场观众互动式喜剧脱口秀",
            category = RadioCategory.COMEDY,
            streamUrl = "https://feeds.danlirencomedy.com/xxlth.xml",
            isRssPodcast = true,
            regionLabel = "北京",
            accentHexStart = 0xFF38291E,
            accentHexEnd = 0xFF7D5C43
        ),
        RadioStation(
            id = "cn_heishuigongyuan",
            name = "黑水公园",
            subtitle = "超人气电影漫谈、冷知识与搞笑吐槽闲聊",
            category = RadioCategory.COMEDY,
            streamUrl = "https://www.ximalaya.com/album/3558668.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF1F2B38,
            accentHexEnd = 0xFF476380
        ),
        RadioStation(
            id = "cn_yingheshuo",
            name = "硬核说",
            subtitle = "奇案纪实、社会趣闻与东北老铁爆笑唠嗑",
            category = RadioCategory.COMEDY,
            streamUrl = "https://www.ximalaya.com/album/5618761.xml",
            isRssPodcast = true,
            regionLabel = "东北",
            accentHexStart = 0xFF30242B,
            accentHexEnd = 0xFF6E5061
        ),
        RadioStation(
            id = "cn_tiancaibushou",
            name = "天才捕手FM",
            subtitle = "大魔宙 · 一线奇人异事与最带劲的真实职业故事",
            category = RadioCategory.COMEDY,
            streamUrl = "https://s1.proxy.wavpub.com/storyhunting.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF282638,
            accentHexEnd = 0xFF5D5782
        ),
        RadioStation(
            id = "cn_chizaogengxin",
            name = "迟早更新",
            subtitle = "探讨科技、设计与城市生活的轻松双人漫谈",
            category = RadioCategory.COMEDY,
            streamUrl = "https://podcast.weareones.com/feed/audio.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF21302D,
            accentHexEnd = 0xFF4B6E67
        ),
        RadioStation(
            id = "cn_danei",
            name = "大内密谈",
            subtitle = "国内头部音乐、电影与城市青年生活方式聊谈",
            category = RadioCategory.COMEDY,
            streamUrl = "https://www.ximalaya.com/album/203355.xml",
            isRssPodcast = true,
            regionLabel = "北京",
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
            regionLabel = "北京",
            accentHexStart = 0xFF1F3026,
            accentHexEnd = 0xFF48735A
        ),

        // ==================== 助眠解压 (雨声 / 古典 / 轻音乐 / 深夜情感陪伴) ====================
        RadioStation(
            id = "cn_rain_ambient",
            name = "雨声轻音乐",
            subtitle = "细雨落窗与舒缓钢琴 · 专注学习与深度助眠",
            category = RadioCategory.SLEEP,
            streamUrl = "https://stream.zeno.fm/689zc32y4x8uv",
            regionLabel = "全国",
            accentHexStart = 0xFF14212E,
            accentHexEnd = 0xFF325270
        ),
        RadioStation(
            id = "cn_pure_rain",
            name = "纯雨声自然白噪音",
            subtitle = "无打扰连续雨声环境音 · 快速静心入眠",
            category = RadioCategory.SLEEP,
            streamUrl = "https://stream.zeno.fm/ckptaagp6x8uv",
            regionLabel = "全国",
            accentHexStart = 0xFF182633,
            accentHexEnd = 0xFF385A78
        ),
        RadioStation(
            id = "cn_sh_classic947",
            name = "上海经典音乐 FM 94.7",
            subtitle = "全国唯一专业古典音乐频率 · 交响与钢琴",
            category = RadioCategory.SLEEP,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/267/64k.mp3",
            regionLabel = "上海",
            accentHexStart = 0xFF232533,
            accentHexEnd = 0xFF53587A
        ),
        RadioStation(
            id = "cn_50_classical",
            name = "50 首经典古典音乐",
            subtitle = "巴赫、莫扎特、肖邦精选纯音 24h 循环",
            category = RadioCategory.SLEEP,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/5022308/64k.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF2B2421,
            accentHexEnd = 0xFF69564E
        ),
        RadioStation(
            id = "cn_hn_hifi",
            name = "天籁之音 Hi-Fi Radio",
            subtitle = "河南广电 · 发烧级舒缓人声与轻音乐",
            category = RadioCategory.SLEEP,
            streamUrl = "http://play-radio-stream3.hndt.com/now/JxkyN5mR/chunklist.m3u8",
            regionLabel = "河南",
            accentHexStart = 0xFF1D2936,
            accentHexEnd = 0xFF425E7A
        ),
        RadioStation(
            id = "cn_hn_soulmusic",
            name = "心灵音乐馆（高清纯音）",
            subtitle = "治愈系轻音乐、钢琴与安静独处时光",
            category = RadioCategory.SLEEP,
            streamUrl = "http://stream3.hndt.com/now/AFqvb0VX/playlist.m3u8",
            regionLabel = "河南",
            accentHexStart = 0xFF1F2E2B,
            accentHexEnd = 0xFF476B64
        ),
        RadioStation(
            id = "cn_star_radio",
            name = "星空电台 STAR RADIO",
            subtitle = "夜空下的舒缓旋律与安静伴眠音乐",
            category = RadioCategory.SLEEP,
            streamUrl = "https://lhttp-hw.qtfm.cn/live/5022379/64k.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF1A2033,
            accentHexEnd = 0xFF3E4C78
        ),
        RadioStation(
            id = "cn_yunmeng_music",
            name = "云梦音乐台",
            subtitle = "轻柔纯音与夜色治愈系歌单直播",
            category = RadioCategory.SLEEP,
            streamUrl = "https://lhttp.qtfm.cn/live/20500187/64k.mp3",
            regionLabel = "全国",
            accentHexStart = 0xFF242236,
            accentHexEnd = 0xFF544E7D
        ),
        RadioStation(
            id = "cn_chengyi_night",
            name = "程一电台 · 深夜陪伴",
            subtitle = "温柔治愈系夜话与情感故事陪伴入眠",
            category = RadioCategory.SLEEP,
            streamUrl = "https://www.ximalaya.com/album/260769.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF2E2233,
            accentHexEnd = 0xFF6D4E7A
        ),
        RadioStation(
            id = "cn_ruixi_night",
            name = "蕊希电台 · 一个人听",
            subtitle = "深夜暖心情感随笔与治愈系晚安电台",
            category = RadioCategory.SLEEP,
            streamUrl = "https://www.ximalaya.com/album/3144025.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF33232A,
            accentHexEnd = 0xFF734D5E
        ),
        RadioStation(
            id = "cn_zhenbianfeng",
            name = "枕边风 Whisper&Roar",
            subtitle = "睡前轻松治愈系聊天、生活分享与晚安陪伴",
            category = RadioCategory.SLEEP,
            streamUrl = "http://rss.lizhi.fm/rss/490028.xml",
            isRssPodcast = true,
            regionLabel = "全国",
            accentHexStart = 0xFF252A38,
            accentHexEnd = 0xFF535E80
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
    ) + BuiltInChinesePodcasts.podcasts

    /** Live FM categories (excludes podcast-only AI_TECH so 直播电台 contains purely live streams). */
    val liveCategories: List<RadioCategory> = listOf(
        RadioCategory.DOMESTIC_FM,
        RadioCategory.FAVORITES,
        RadioCategory.CN_MUSIC,
        RadioCategory.NEWS,
        RadioCategory.CULTURE,
        RadioCategory.COMEDY,
        RadioCategory.SLEEP,
        RadioCategory.GLOBAL
    )

    /** Curated Chinese podcast genre tabs inside the 精品播客 channel. */
    val podcastGenres: List<String> = listOf(
        "全部",
        "收藏",
        "科技商业",
        "人文文化",
        "音乐影视",
        "故事脱口秀",
        "生活闲聊"
    )

    fun resolvePodcastGenre(station: RadioStation): String {
        val valid = setOf("科技商业", "人文文化", "音乐影视", "故事脱口秀", "生活闲聊")
        if (station.subCategory in valid) return station.subCategory
        val text = "${station.name} ${station.subtitle}".lowercase()
        return when {
            station.category == RadioCategory.AI_TECH || station.category == RadioCategory.NEWS -> "科技商业"
            station.category == RadioCategory.COMEDY -> "故事脱口秀"
            station.category == RadioCategory.CN_MUSIC -> "音乐影视"
            station.category == RadioCategory.SLEEP -> "生活闲聊"
            text.contains("故事") || text.contains("脱口秀") || text.contains("喜剧") || text.contains("相声") -> "故事脱口秀"
            text.contains("音乐") || text.contains("电影") || text.contains("影视") || text.contains("游戏") -> "音乐影视"
            text.contains("科技") || text.contains("商业") || text.contains("ai") || text.contains("硅谷") || text.contains("财经") -> "科技商业"
            else -> "人文文化"
        }
    }

    /**
     * Ordered secondary sub-categories for each primary [RadioCategory].
     * Every station maps deterministically to exactly ONE sub-category inside its unique
     * primary category — guaranteeing zero duplicates across both primary and secondary views.
     */
    fun subCategoriesFor(category: RadioCategory): List<String> = when (category) {
        RadioCategory.DOMESTIC_FM -> listOf("全国·卫视", "京津华北", "华东江浙", "粤港澳", "川渝西南", "华中东北", "在线扩展")
        RadioCategory.CN_MUSIC -> listOf("全国热歌", "京沪都市", "粤语港乐", "华东江浙", "各地音乐", "怀旧民谣")
        RadioCategory.NEWS -> listOf("新闻直播", "财经股市", "商业播客")
        RadioCategory.CULTURE -> listOf("故事评书", "文艺戏曲", "人文播客")
        RadioCategory.COMEDY -> listOf("相声广播", "喜剧播客")
        RadioCategory.SLEEP -> listOf("纯音助眠", "古典音乐", "深夜夜话")
        RadioCategory.AI_TECH -> listOf("中文科技", "海外前沿")
        RadioCategory.GLOBAL -> listOf("国际新闻", "无广告音乐")
        RadioCategory.FAVORITES -> listOf("直播电台", "播客节目")
    }

    fun resolveSubCategory(station: RadioStation, currentView: RadioCategory = station.category): String {
        if (currentView == RadioCategory.FAVORITES) {
            return if (station.isRssPodcast) "播客节目" else "直播电台"
        }
        if (station.subCategory.isNotBlank()) return station.subCategory
        val r = station.regionLabel
        val n = station.name
        return when (station.category) {
            RadioCategory.DOMESTIC_FM -> when {
                station.id.startsWith("cn_rb_") -> "在线扩展"
                r == "全国" || n.contains("CCTV") || n.contains("卫视") || n.contains("CRI") -> "全国·卫视"
                r in setOf("北京", "天津", "河北", "山西") -> "京津华北"
                r in setOf("上海", "江苏", "浙江", "杭州", "南京", "安徽", "福建", "厦门", "山东", "青岛", "江西") -> "华东江浙"
                r in setOf("广东", "广州", "深圳", "广西", "海南", "香港", "港澳", "大湾区") -> "粤港澳"
                r in setOf("四川", "成都", "重庆", "云南", "贵州") -> "川渝西南"
                else -> "华中东北"
            }
            RadioCategory.CN_MUSIC -> when {
                n.contains("怀旧") || n.contains("80后") || n.contains("民谣") || n.contains("经典") && !n.contains("上海") && !n.contains("AsiaFM") -> "怀旧民谣"
                r in setOf("广东", "广州", "深圳", "香港", "港澳") || n.contains("粤语") || n.contains("两广") -> "粤语港乐"
                r in setOf("北京", "上海") -> "京沪都市"
                r in setOf("浙江", "江苏", "南京", "安徽", "福建", "厦门", "青岛", "山东") -> "华东江浙"
                r == "全国" -> "全国热歌"
                else -> "各地音乐"
            }
            RadioCategory.NEWS -> when {
                station.isRssPodcast -> "商业播客"
                n.contains("经济") || n.contains("财经") || n.contains("股市") -> "财经股市"
                else -> "新闻直播"
            }
            RadioCategory.CULTURE -> when {
                station.isRssPodcast -> "人文播客"
                n.contains("文艺") || n.contains("戏曲") || n.contains("电视剧") -> "文艺戏曲"
                else -> "故事评书"
            }
            RadioCategory.COMEDY -> if (station.isRssPodcast) "喜剧播客" else "相声广播"
            RadioCategory.SLEEP -> when {
                station.isRssPodcast -> "深夜夜话"
                n.contains("古典") || n.contains("经典音乐") -> "古典音乐"
                else -> "纯音助眠"
            }
            RadioCategory.AI_TECH -> if (r == "国际") "海外前沿" else "中文科技"
            RadioCategory.GLOBAL -> if (n.contains("BBC") || n.contains("NPR")) "国际新闻" else "无广告音乐"
            RadioCategory.FAVORITES -> if (station.isRssPodcast) "播客节目" else "直播电台"
        }
    }
}
