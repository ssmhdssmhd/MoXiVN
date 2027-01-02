package com.v2ray.ang


import com.v2ray.ang.handler.CloudSourceRegistry

object AppConfig {

    /** The application's package name. */
    const val ANG_PACKAGE = BuildConfig.APPLICATION_ID
    const val TAG = BuildConfig.APPLICATION_ID

    /** Directory names used in the app's file system. */
    const val DIR_ASSETS = "assets"

    const val WEBDAV_BACKUP_DIR = "backups"
    const val WEBDAV_BACKUP_FILE_NAME = "backup_ng.zip"

    /** Legacy configuration keys. */
    const val ANG_CONFIG = "ang_config"

    // Default subscription ID for ungrouped servers
    const val DEFAULT_SUBSCRIPTION_ID = "__default_subscription__"

    /** Preferences mapped to MMKV storage. */
    const val PREF_SNIFFING_ENABLED = "pref_sniffing_enabled"
    const val PREF_ROUTE_ONLY_ENABLED = "pref_route_only_enabled"
    const val PREF_PER_APP_PROXY = "pref_per_app_proxy"
    const val PREF_PER_APP_PROXY_SET = "pref_per_app_proxy_set"
    const val PREF_BYPASS_APPS = "pref_bypass_apps"
    const val PREF_LOCAL_DNS_ENABLED = "pref_local_dns_enabled"
    const val PREF_FAKE_DNS_ENABLED = "pref_fake_dns_enabled"
    const val PREF_APPEND_HTTP_PROXY = "pref_append_http_proxy"
    const val PREF_LOCAL_DNS_PORT = "pref_local_dns_port"
    const val PREF_VPN_DNS = "pref_vpn_dns"
    const val PREF_VPN_BYPASS_LAN = "pref_vpn_bypass_lan"
    const val PREF_VPN_INTERFACE_ADDRESS_CONFIG_INDEX = "pref_vpn_interface_address_config_index"
    const val PREF_VPN_MTU = "pref_vpn_mtu"
    const val PREF_ROUTING_DOMAIN_STRATEGY = "pref_routing_domain_strategy"
    const val PREF_ROUTING_RULESET = "pref_routing_ruleset"
    const val PREF_MUX_ENABLED = "pref_mux_enabled"
    const val PREF_MUX_CONCURRENCY = "pref_mux_concurrency"
    const val PREF_MUX_XUDP_CONCURRENCY = "pref_mux_xudp_concurrency"
    const val PREF_MUX_XUDP_QUIC = "pref_mux_xudp_quic"
    const val PREF_FRAGMENT_ENABLED = "pref_fragment_enabled"
    const val PREF_FRAGMENT_PACKETS = "pref_fragment_packets"
    const val PREF_FRAGMENT_LENGTH = "pref_fragment_length"
    const val PREF_FRAGMENT_INTERVAL = "pref_fragment_interval"
    const val PREF_FRAGMENT_MAXSPLIT = "pref_fragment_maxsplit"
    const val PREF_HYSTERIA_PORT_HOPPING_INTERVAL = "pref_hysteria_port_hopping_interval"
    const val PREF_OBSERVATORY_LEAST_PING_INTERVAL = "pref_observatory_least_ping_interval"
    const val PREF_OBSERVATORY_LEAST_LOAD_INTERVAL = "pref_observatory_least_load_interval"
    const val PREF_OBSERVATORY_LEAST_LOAD_METHOD = "pref_observatory_least_load_method"
    const val PREF_OBSERVATORY_LEAST_LOAD_SAMPLING = "pref_observatory_least_load_sampling"
    const val PREF_OBSERVATORY_LEAST_LOAD_TIMEOUT = "pref_observatory_least_load_timeout"
    const val SUBSCRIPTION_UPDATE_TASK_NAME = "subscription_updater"
    const val SUBSCRIPTION_MIN_INTERVAL_MINUTES = 15L
    const val PREF_SPEED_ENABLED = "pref_speed_enabled"
    const val PREF_CONFIRM_REMOVE = "pref_confirm_remove"
    const val PREF_DOUBLE_COLUMN_DISPLAY = "pref_double_column_display"

    /** Node list style: "1" is the glass list, "2" is the flat card list. */
    const val PREF_LIST_LAYOUT = "pref_list_layout"
    const val LAYOUT_STYLE_GLASS = "1"
    const val LAYOUT_STYLE_CARD = "2"

    const val PREF_GROUP_ALL_DISPLAY = "pref_group_all_display"
    const val PREF_LANGUAGE = "pref_language"
    const val PREF_APP_LOCALE_MIGRATED = "pref_app_locale_migrated"
    const val PREF_UI_MODE_NIGHT = "pref_ui_mode_night"
    const val PREF_DYNAMIC_COLOR = "pref_dynamic_color"
    const val PREF_IPV6_ENABLED = "pref_ipv6_enabled"
    const val PREF_PREFER_IPV6 = "pref_prefer_ipv6"
    const val PREF_PROXY_SHARING = "pref_proxy_sharing_enabled"
    const val PREF_ENABLE_LOCAL_PROXY = "pref_enable_local_proxy"
    const val PREF_SOCKS_PORT = "pref_socks_port"
    const val PREF_DYNAMIC_SOCKS_PORT = "pref_dynamic_socks_port"
    const val PREF_RUNTIME_SOCKS_PORT = "pref_runtime_socks_port"
    const val PREF_SOCKS_USERNAME = "pref_socks_username"
    const val PREF_SOCKS_PASSWORD = "pref_socks_password"
    const val PREF_SOCKS_ENABLE_UDP = "pref_socks_enable_udp"
    const val PREF_REMOTE_DNS = "pref_remote_dns"
    const val PREF_DOMESTIC_DNS = "pref_domestic_dns"
    const val PREF_DNS_VALIDATE_REGION = "pref_dns_validate_region"
    const val PREF_DNS_HOSTS = "pref_dns_hosts"
    const val PREF_DNS_PARALLEL_QUERY = "pref_dns_parallel_query"
    const val PREF_DNS_SERVE_STALE = "pref_dns_serve_stale"
    const val PREF_DELAY_TEST_URL = "pref_delay_test_url"
    const val PREF_IP_API_URL = "pref_ip_api_url"
    const val PREF_LOGLEVEL = "pref_core_loglevel"

    /** Forwarding engine in use; only [CORE_TYPE_XRAY] is wired up today. */
    const val PREF_CORE_TYPE = "pref_core_type"
    const val CORE_TYPE_XRAY = "xray"
    const val CORE_TYPE_SINGBOX = "singbox"
    const val PREF_OUTBOUND_DOMAIN_RESOLVE_METHOD = "pref_outbound_domain_resolve_method"
    const val PREF_MODE = "pref_mode"
    const val PREF_ROOT_MODE_ENABLE = "pref_root_mode_enabled"
    const val PREF_ROOT_LAN_SHARING = "pref_root_lan_sharing"
    const val PREF_IS_BOOTED = "pref_is_booted"
    const val PREF_CHECK_UPDATE_PRE_RELEASE = "pref_check_update_pre_release"

    /** Wall-clock time of the last silent launch update check, so opening the app does not spam it. */
    const val PREF_UPDATE_CHECKED_AT = "pref_update_checked_at"
    const val PREF_GEO_FILES_SOURCES = "pref_geo_files_sources"
    const val PREF_USE_HEV_TUNNEL = "pref_use_hev_tunnel_v2"
    const val PREF_HEV_TUNNEL_LOGLEVEL = "pref_hev_tunnel_loglevel"
    const val PREF_HEV_TUNNEL_RW_TIMEOUT = "pref_hev_tunnel_rw_timeout_v2"
    const val PREF_UPDATE_SUBSCRIPTION = "pref_update_subscription"
    const val PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION = "pref_auto_test_after_update_subscription"
    const val PREF_AUTO_REMOVE_INVALID_AFTER_TEST = "pref_auto_remove_invalid_after_test"
    const val PREF_AUTO_SORT_AFTER_TEST = "pref_auto_sort_after_test"
    const val PREF_STARTUP_AUTO_TEST = "pref_startup_auto_test"
    const val PREF_AUTO_SWITCH_NODE = "pref_auto_switch_node"
    const val PREF_BACKGROUND_SUB_UPDATE = "pref_background_sub_update"
    const val PREF_PAUSE_ON_CONNECT = "pref_pause_on_connect"
    const val PREF_HOME_PAGE = "pref_home_page"
    const val PREF_HOME_TARGET_GROUP = "pref_home_target_group"

    /** Virtual group id for the one-tap home page; never persisted as a subscription id. */
    const val HOME_GROUP_ID = "__home__"
    const val PREF_REAL_PING_CONCURRENCY = "pref_real_ping_concurrency"
    const val PREF_ENABLE_BUILTIN_CLOUD = "pref_enable_builtin_cloud"

    /** Set once every built-in cloud has been seeded on a fresh install. */
    const val PREF_CLOUD_FIRST_RUN_SEEDED = "pref_cloud_first_run_seeded"

    const val PREF_CLOUD_COUNTRY = "pref_cloud_country"
    const val PREF_PROTOCOL_FILTER = "pref_protocol_filter"

    /** Cache keys. */
    const val CACHE_SUBSCRIPTION_ID = "cache_subscription_id"

    /** Protocol identifiers. */
    const val PROTOCOL_FREEDOM = "freedom"

    /** Broadcast actions. */
    const val BROADCAST_ACTION_SERVICE = "$ANG_PACKAGE.action.service"
    const val BROADCAST_ACTION_ACTIVITY = "$ANG_PACKAGE.action.activity"
    const val BROADCAST_ACTION_WIDGET_CLICK = "$ANG_PACKAGE.action.widget.click"

    /** Intent extras. */
    const val EXTRA_REFRESH_AFTER_IMPORT = "$ANG_PACKAGE.extra.REFRESH_AFTER_IMPORT"

    /** Tasker extras. */
    const val TASKER_EXTRA_BUNDLE = "com.twofortyfouram.locale.intent.extra.BUNDLE"
    const val TASKER_EXTRA_STRING_BLURB = "com.twofortyfouram.locale.intent.extra.BLURB"
    const val TASKER_EXTRA_BUNDLE_SWITCH = "tasker_extra_bundle_switch"
    const val TASKER_EXTRA_BUNDLE_GUID = "tasker_extra_bundle_guid"
    const val TASKER_DEFAULT_GUID = "Default"

    /** Tags for different proxy modes. */
    const val TAG_PROXY = "proxy"
    const val TAG_DIRECT = "direct"
    const val TAG_BLOCKED = "block"
    const val TAG_FRAGMENT = "fragment"
    const val TAG_DNS = "dns-module"
    const val TAG_DOMESTIC_DNS = "domestic-dns"
    const val TAG_BALANCER = "balancer-main"
    const val TAG_BALANCER_PRE = "balancer"

    /** Network-related constants. */
    const val UPLINK = "uplink"
    const val DOWNLINK = "downlink"

    /** URLs for various resources. */
    const val GITHUB_URL = "https://github.com"
    const val GITHUB_RAW_URL = "https://raw.githubusercontent.com"
    const val GITHUB_DOWNLOAD_URL = "$GITHUB_URL/%s/releases/latest/download"
    const val ANDROID_PACKAGE_NAME_LIST_URL = "$GITHUB_RAW_URL/2dust/androidpackagenamelist/master/proxy.txt"
    const val APP_URL = "$GITHUB_URL/ssmhdssmhd/MoXiVN"
    const val APP_API_URL = "https://api.github.com/repos/ssmhdssmhd/MoXiVN/releases"
    const val APP_ISSUES_URL = "$APP_URL/issues"
    const val APP_WIKI_MODE = "$APP_URL/wiki/Mode"
    const val APP_PRIVACY_POLICY = "$GITHUB_RAW_URL/ssmhdssmhd/MoXiVN/main/README.md"
    const val APP_PROMOTION_URL = "aHR0cHM6Ly9naXRodWIuY29tL3NzbWhkc3NtaGQvTW9YaVZO"
    const val TG_CHANNEL_URL = "https://github.com/ssmhdssmhd/MoXiVN"

    /** GitHub mirrors reachable from mainland China, used for app updates and raw node lists. */
    val GITHUB_MIRRORS = listOf(
        "https://gh-proxy.com/",
        "https://ghproxy.net/",
        "https://ghfast.top/",
        "https://ghproxy.cc/",
        "https://hub.gitmirror.com/",
        "https://github.moeyy.xyz/",
        "https://gh.llkk.cc/"
    )

    /** Built-in cloud node subscription. */
    const val CLOUD_SUB_URL = "https://asfn.awafuns.cn/api/nodes.json"
    const val CLOUD_SUB_REMARKS = "云端 1"

    /** Public free-node collection maintained on GitHub. */
    const val CLOUD_SUB_URL_2 =
        "https://raw.githubusercontent.com/ermaozi/get_subscribe/main/subscribe/v2ray.txt"
    const val CLOUD_SUB_REMARKS_2 = "云端 2"

    /** Additional public free-node collections maintained on GitHub. */
    const val CLOUD_SUB_URL_3 =
        "https://raw.githubusercontent.com/peasoft/NoMoreWalls/master/list.txt"
    const val CLOUD_SUB_REMARKS_3 = "云端 3"
    const val CLOUD_SUB_URL_4 =
        "https://raw.githubusercontent.com/mahdibland/ShadowsocksAggregator/master/Eternity.txt"
    const val CLOUD_SUB_REMARKS_4 = "云端 4"
    const val CLOUD_SUB_URL_5 =
        "https://raw.githubusercontent.com/mfuu/FreeProxies/main/sub"
    const val CLOUD_SUB_REMARKS_5 = "云端 5"
    /**
     * openproxylist republishes a free pool several times a day as a base64 subscription; "云端 6".
     * The earlier ripaojiedian list shrank to a couple of dozen nodes and is merged in as an extra
     * until it recovers.
     */
    const val CLOUD_SUB_URL_6 =
        "https://raw.githubusercontent.com/roosterkid/openproxylist/main/V2RAY_BASE64.txt"
    const val CLOUD_SUB_REMARKS_6 = "云端 6"

    /** Endpoints merged into [CLOUD_SUB_URL_6]. */
    val CLOUD_SUB_EXTRA_URLS_6 = listOf(CLOUD_SUB_URL_6_LEGACY)

    /**
     * Cloudflare-hosted free-node collection. The host blocks mainland requests, so updates must
     * go through a relay: the update path tries the local proxy first and only then the direct
     * connection.
     */
    const val CLOUD_SUB_URL_7 = "https://shadows-back.pages.dev/all"
    const val CLOUD_SUB_REMARKS_7 = "云端 7"

    /** GitHub free-node lists refreshed daily; mirrors cover blocked raw downloads. */
    const val CLOUD_SUB_URL_8 =
        "https://raw.githubusercontent.com/0xRadikal/Free-v2ray-Configs/main/verified/configs.txt"
    const val CLOUD_SUB_REMARKS_8 = "云端 8"
    const val CLOUD_SUB_URL_9 =
        "https://raw.githubusercontent.com/10Dream/sub-mod/main/sub/normal/patterniha-Free-Configs.txt"
    const val CLOUD_SUB_REMARKS_9 = "云端 9"

    /** The 10Dream list often drops to a few dozen nodes, so a second daily list is merged in. */
    val CLOUD_SUB_EXTRA_URLS_9 = listOf(
        "https://raw.githubusercontent.com/ts-sf/fly/main/v2",
    )

    /**
     * proxypool node pool. The site only publishes per-protocol subscriptions, so "云端 10" uses
     * the SIP002 (ss) endpoint as its primary URL and merges the remaining protocols listed in
     * [CLOUD_SUB_EXTRA_URLS_10] on every update.
     */
    const val CLOUD_SUB_URL_10 = "https://proxypool.link/sip002/sub"
    const val CLOUD_SUB_REMARKS_10 = "云端 10"

    /**
     * Extra endpoints merged into the primary URL above. The GitHub list is the same pool published
     * on a mainland-reachable route, so a blocked proxypool.link still refreshes the cloud.
     */
    val CLOUD_SUB_EXTRA_URLS_10 = listOf(
        "https://proxypool.link/vmess/sub",
        "https://proxypool.link/trojan/sub",
        CLOUD_SUB_URL_10_LEGACY,
    )

    /** Previous cloud 10 source, kept as the GitHub fallback and for the subscription migration. */
    const val CLOUD_SUB_URL_10_LEGACY =
        "https://raw.githubusercontent.com/snakem982/proxypool/main/source/v2ray-2.txt"

    /** Large mixed-protocol aggregator refreshed every few hours; "云端 11". */
    const val CLOUD_SUB_URL_11 =
        "https://raw.githubusercontent.com/mahdibland/V2RayAggregator/master/sub/sub_merge.txt"
    const val CLOUD_SUB_REMARKS_11 = "云端 11"

    /** Large mixed-protocol collector; "云端 12". */
    const val CLOUD_SUB_URL_12 =
        "https://raw.githubusercontent.com/ALIILAPRO/v2rayNG-Config/main/server.txt"
    const val CLOUD_SUB_REMARKS_12 = "云端 12"

    /** Previous cloud 12 source, kept so a saved subscription moves to the list above. */
    const val CLOUD_SUB_URL_12_LEGACY =
        "https://raw.githubusercontent.com/zhuhaiuk/free-nodes/main/nodes.txt"

    /**
     * nodes.zhuhai.uk only publishes a handful of nodes now, so a telegram collector and the site's
     * extra list are merged in to keep the cloud usable.
     */
    val CLOUD_SUB_EXTRA_URLS_12 = listOf(
        "https://raw.githubusercontent.com/zhuhaiuk/free-nodes/main/extra_nodes.txt",
        "https://raw.githubusercontent.com/Kwinshadow/TelegramV2rayCollector/main/sublinks/mix.txt",
    )

    /** Hourly refreshed open-proxy list; "云端 13". */
    const val CLOUD_SUB_URL_13 =
        "https://raw.githubusercontent.com/roosterkid/openproxylist/main/V2RAY_RAW.txt"
    const val CLOUD_SUB_REMARKS_13 = "云端 13"

    /**
     * nodesfree.github.io advertises this subscription but serves it as an empty file, so it is kept
     * as a standby source; its nodes merge in automatically once the site publishes content again.
     */
    const val CLOUD_SUB_URL_13_STANDBY = "https://nodesfree.github.io/v2raynode/v2ray.txt"
    val CLOUD_SUB_EXTRA_URLS_13 = listOf(CLOUD_SUB_URL_13_STANDBY)

    /** Mixed-protocol collector refreshed several times a day; "云端 14". */
    const val CLOUD_SUB_URL_14 =
        "https://raw.githubusercontent.com/MhdiTaheri/V2rayCollector/main/sub/mix"
    const val CLOUD_SUB_REMARKS_14 = "云端 14"

    /**
     * Previous cloud 14 source. clashgithub.com answers its index page with 403, so the saved
     * subscription is repointed to [CLOUD_SUB_URL_14] and the URL is kept for that migration only.
     */
    const val CLOUD_SUB_URL_14_LEGACY = "https://clashgithub.com/"

    /** Previous cloud 6 source, merged as an extra and kept for the subscription migration. */
    const val CLOUD_SUB_URL_6_LEGACY =
        "https://raw.githubusercontent.com/ripaojiedian/freenode/main/sub"

    /** Built-in clouds that aggregate several endpoints, keyed by their primary URL. */
    private val CLOUD_EXTRA_URLS: Map<String, List<String>> = mapOf(
        CLOUD_SUB_URL_6 to CLOUD_SUB_EXTRA_URLS_6,
        CLOUD_SUB_URL_9 to CLOUD_SUB_EXTRA_URLS_9,
        CLOUD_SUB_URL_10 to CLOUD_SUB_EXTRA_URLS_10,
        CLOUD_SUB_URL_12 to CLOUD_SUB_EXTRA_URLS_12,
        CLOUD_SUB_URL_13 to CLOUD_SUB_EXTRA_URLS_13,
    )

    /** Endpoints merged into [url] when it is the primary URL of a multi-source cloud. */
    fun cloudSubscriptionExtraUrls(url: String): List<String> = CLOUD_EXTRA_URLS[url].orEmpty()

    val BUILTIN_CLOUD_SUBSCRIPTION_URLS = setOf(
        CLOUD_SUB_URL,
        CLOUD_SUB_URL_2,
        CLOUD_SUB_URL_3,
        CLOUD_SUB_URL_4,
        CLOUD_SUB_URL_5,
        CLOUD_SUB_URL_6,
        CLOUD_SUB_URL_7,
        CLOUD_SUB_URL_8,
        CLOUD_SUB_URL_9,
        CLOUD_SUB_URL_10,
        CLOUD_SUB_URL_11,
        CLOUD_SUB_URL_12,
        CLOUD_SUB_URL_13,
        CLOUD_SUB_URL_14,
    )

    fun isBuiltinCloudSubscriptionUrl(url: String): Boolean =
        url in BUILTIN_CLOUD_SUBSCRIPTION_URLS || CloudSourceRegistry.isBuiltinUrl(url)

    fun shouldShowCloudSubscription(url: String, cloudEnabled: Boolean): Boolean =
        cloudEnabled || !isBuiltinCloudSubscriptionUrl(url)

    /**
     * Published cloud source manifest, tried in order. The main branch is the one the maintenance
     * job commits to; the release branch is the fallback until the file reaches main.
     */
    val CLOUD_SOURCE_MANIFEST_URLS = listOf(
        "$GITHUB_RAW_URL/ssmhdssmhd/MoXiVN/main/cloud_sources.json",
        "$GITHUB_RAW_URL/ssmhdssmhd/MoXiVN/effective-engine/cloud_sources.json",
    )

    const val DELAY_TEST_URL = "https://www.gstatic.com/generate_204"
    const val DELAY_TEST_URL2 = "https://www.google.com/generate_204"
    const val OBSERVATORY_LEAST_PING_INTERVAL = "3m"
    const val OBSERVATORY_LEAST_LOAD_INTERVAL = "5m"
    const val OBSERVATORY_LEAST_LOAD_METHOD = "HEAD"
    const val OBSERVATORY_LEAST_LOAD_SAMPLING = "2"
    const val OBSERVATORY_LEAST_LOAD_TIMEOUT = "30s"

    //    const val IP_API_URL = "https://speed.cloudflare.com/meta"
    const val IP_API_URL = "https://api.ip.sb/geoip"

    /** DNS server addresses. */
    const val DNS_PROXY = "https://cloudflare-dns.com/dns-query"
    const val DNS_DIRECT = "223.5.5.5"
    const val DNS_VPN = "1.1.1.1"
    const val GEOSITE_PRIVATE = "geosite:private"
    const val GEOSITE_CN = "geosite:cn"
    const val GEOIP_PRIVATE = "geoip:private"
    const val GEOIP_CN = "geoip:cn"

    /** Geo data file names. */
    const val GEOSITE_DAT = "geosite.dat"
    const val GEOIP_DAT = "geoip.dat"
    const val GEOIP_ONLY_CN_PRIVATE_DAT = "geoip-only-cn-private.dat"
    const val GEOIP_ONLY_CN_PRIVATE_URL = "$GITHUB_RAW_URL/Loyalsoldier/geoip/release/$GEOIP_ONLY_CN_PRIVATE_DAT"

    /** Ports and addresses for various services. */
    const val PORT_LOCAL_DNS = "10853"
    const val PORT_SOCKS = "10808"
    const val WIREGUARD_LOCAL_ADDRESS_V4 = "172.16.0.2/32"
    const val WIREGUARD_LOCAL_ADDRESS_V6 = "2606:4700:110:8f81:d551:a0:532e:a2b3/128"
    const val WIREGUARD_LOCAL_MTU = "1420"
    const val WIREGUARD_LOCAL_REMOTE_DNS = "1.1.1.1,1.0.0.1,2606:4700:4700::1111,2606:4700:4700::1001"
    const val MASQUE_LOCAL_ADDRESS_V4 = "172.16.0.2/32"
    const val MASQUE_LOCAL_ADDRESS_V6 = "2606:4700:110:8a36::2/128"
    const val MASQUE_LOCAL_REMOTE_DNS = "1.1.1.1,1.0.0.1,2606:4700:4700::1111,2606:4700:4700::1001"

    const val LOOPBACK = "127.0.0.1"

    /** Shared defaults for settings shown in the UI and consumed by config generation. */
    const val DEFAULT_SOCKS_ENABLE_UDP = true
    const val DEFAULT_OUTBOUND_DOMAIN_RESOLVE_METHOD = "1"
    const val DEFAULT_VPN_BYPASS_LAN = "1"
    const val DEFAULT_HEV_TUNNEL_LOGLEVEL = "warn"
    const val DEFAULT_MUX_XUDP_CONCURRENCY = "8"

    /** Message constants for communication. */
    const val MSG_REGISTER_CLIENT = 1
    const val MSG_STATE_RUNNING = 11
    const val MSG_STATE_NOT_RUNNING = 12
    const val MSG_UNREGISTER_CLIENT = 2
    const val MSG_STATE_START = 3
    const val MSG_STATE_START_SUCCESS = 31
    const val MSG_STATE_START_FAILURE = 32
    const val MSG_STATE_STOP = 4
    const val MSG_STATE_STOP_SUCCESS = 41
    const val MSG_STATE_RESTART = 5
    const val MSG_MEASURE_DELAY = 6
    const val MSG_MEASURE_DELAY_RESULT = 61
    const val MSG_MEASURE_DELAY_CANCEL = 62
    const val MSG_MEASURE_CONFIG_START = 7
    const val MSG_MEASURE_CONFIG_CANCEL = 71
    const val MSG_MEASURE_CONFIG_SUCCESS = 72
    const val MSG_MEASURE_CONFIG_NOTIFY = 73
    const val MSG_MEASURE_CONFIG_FINISH = 74

    const val MSG_SUB_UPDATE_START = 8
    const val MSG_SUB_UPDATE_CANCEL = 81
    const val MSG_SUB_UPDATE_FINISH = 82

    /** Notification channel IDs and names. */
    // Use a new ID because Android does not let an app raise an existing channel's importance.
    const val RAY_NG_CHANNEL_ID = "CORE_M_CH_ID_V2"

    /** Protocols Scheme **/
    const val VMESS = "vmess://"
    const val CUSTOM = ""
    const val SHADOWSOCKS = "ss://"
    const val SOCKS = "socks://"
    const val SOCKS4 = "socks4://"
    const val SOCKS5 = "socks5://"
    const val HTTP = "http://"
    const val VLESS = "vless://"
    const val TROJAN = "trojan://"
    const val WIREGUARD = "wireguard://"
    const val TUIC = "tuic://"
    const val HYSTERIA = "hysteria://"
    const val HYSTERIA2 = "hysteria2://"
    const val MASQUE = "masque://"
    const val HY2 = "hy2://"
    const val V2RAYNFMTS = "v2rayn://"

    /** Give a good name to this, IDK*/
    const val VPN = "VPN"
    const val VPN_MTU = 1500

    /** Root (system-wide) mode runtime constants. */
    const val ROOT_RUNTIME_DIR = "sys_cache"
    const val ROOT_IPTABLES_CHAIN = "CORE_FILTER"
    const val ROOT_FWMARK = 255            // defensive RETURN tag; hev's only upstream socket is loopback (already bypassed)
    const val ROOT_MARK_ROUTE = 1          // packets we want pushed into the tun device
    const val ROOT_DNS_TETHER_UID = 1052   // AID_DNS_TETHER: netd forwards hotspot clients' DNS under this uid
    const val ROOT_ROUTE_TABLE = 2024
    const val ROOT_RULE_PRIORITY = 1000
    const val ROOT_TUN_NAME = "utun7788"
    const val ROOT_TUN_ADDR_V4 = "198.18.0.1/15"
    const val ROOT_TUN_ADDR_V6 = "fdfe:dcba:9876::1/64"

    // hev-socks5-tunnel run as a standalone root binary (reuses the same project already
    // bundled for the VPN hev path; distinct filename from the JNI lib to avoid collision).
    const val ROOT_TUN2SOCKS_BIN = "libhevsockstun.so"
    const val ROOT_FWD_CHAIN = "CORE_FWD"   // FORWARD chain for LAN/tethering sharing
    const val ROOT_DNS_CHAIN = "CORE_DNS"   // nat chain for tethered-client DNS DNAT
    const val ROOT_DNS_OUT_CHAIN = "CORE_DNS_OUT"  // nat chain for device DNS DNAT (root mode)
    const val ROOT_V6_CHAIN = "CORE6_FILTER"       // ip6tables filter/OUTPUT chain: blackhole native IPv6 when it isn't tunneled
    const val ROOT_V6_FWD_CHAIN = "CORE6_FWD" // ip6tables FORWARD chain: route or reject tethered clients' native IPv6
    const val ROOT_V6_PRE_CHAIN = "CORE6_PRE" // ip6tables mangle/PREROUTING chain: mark forwarded clients' IPv6 into the tun
    const val ROOT_LAN_DNS = "1.1.1.1"          // fallback IPv4 resolver for DNS DNAT when no plain-IPv4 remote DNS is configured
    const val ROOT_LAN_DNS_V6 = "2606:4700:4700::1111" // fallback IPv6 resolver for device DNS DNAT when no plain-IPv6 remote DNS is configured
    const val ROOT_OOM_SCORE = "-1000"          // oom_score_adj that makes the LMK never kill us

    /** hev-sock5-tunnel read-write-timeout value */
    const val HEVTUN_RW_TIMEOUT = "300,60"

    // Google API rule constants
    const val GOOGLEAPIS_CN_DOMAIN = "domain:googleapis.cn"
    const val GOOGLEAPIS_COM_DOMAIN = "googleapis.com"

    // Android Private DNS constants
    const val DNS_ALIDNS_DOMAIN = "dns.alidns.com"
    const val DNS_CISCO_SSE_DOMAIN = "dns.sse.cisco.com"
    const val DNS_CISCO_UMBRELLA_DOMAIN = "dns.umbrella.com"
    const val DNS_CLOUDFLARE_ONE_DOMAIN = "one.one.one.one"
    const val DNS_CLOUDFLARE_ONEDOT_DNS_DOMAIN = "1dot1dot1dot1.cloudflare-dns.com"
    const val DNS_CLOUDFLARE_DNS_COM_DOMAIN = "dns.cloudflare.com"
    const val DNS_CLOUDFLARE_DNS_DOMAIN = "cloudflare-dns.com"
    const val DNS_CLOUDFLARE_WARP_DOMAIN = "engage.cloudflareclient.com"
    const val DNS_DNSPOD_DOH_DOMAIN = "doh.pub"
    const val DNS_DNSPOD_DOT_DOMAIN = "dot.pub"
    const val DNS_GOOGLE_DOMAIN = "dns.google"
    const val DNS_QUAD9_DOMAIN = "dns.quad9.net"
    const val DNS_SB_DOMAIN = "dns.sb"
    const val DNS_YANDEX_DOMAIN = "common.dot.dns.yandex.net"

    const val DEFAULT_PORT = 443
    const val DEFAULT_SECURITY = "auto"
    const val DEFAULT_LEVEL = 8
    const val DEFAULT_NETWORK = "tcp"
    const val TLS = "tls"
    const val REALITY = "reality"
    const val HEADER_TYPE_HTTP = "http"

    /** Default storage service of the Xray-core xdrive transport ("service" field). */
    const val XDRIVE_SERVICE_GOOGLE_DRIVE = "google-drive"

    const val UNIDENTIFIED_PACKAGE = "__unknown_app__"

    val DNS_ALIDNS_ADDRESSES = arrayListOf("223.5.5.5", "223.6.6.6", "2400:3200::1", "2400:3200:baba::1")
    val DNS_CISCO_SSE_ADDRESSES = arrayListOf("208.67.220.220", "208.67.222.222", "2620:119:35::35", "2620:119:53::53")
    val DNS_CISCO_UMBRELLA_ADDRESSES = arrayListOf("208.67.220.220", "208.67.222.222", "2620:119:35::35", "2620:119:53::53")
    val DNS_CLOUDFLARE_ONE_ADDRESSES = arrayListOf("1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001")
    val DNS_CLOUDFLARE_ONEDOT_DNS_ADDRESSES = arrayListOf("1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001")
    val DNS_CLOUDFLARE_DNS_COM_ADDRESSES = arrayListOf("162.159.61.8", "172.64.41.8", "2a06:98c1:52::8", "2803:f800:53::8")
    val DNS_CLOUDFLARE_DNS_ADDRESSES = arrayListOf("104.16.248.249", "104.16.249.249", "2606:4700::6810:f8f9", "2606:4700::6810:f9f9")
    val DNS_CLOUDFLARE_WARP_ADDRESSES = arrayListOf("162.159.192.1", "2606:4700:d0::a29f:c001")
    val DNS_DNSPOD_DOH_ADDRESSES = arrayListOf("1.12.12.12", "120.53.53.53")
    val DNS_DNSPOD_DOT_ADDRESSES = arrayListOf("1.12.12.12", "120.53.53.53")
    val DNS_GOOGLE_ADDRESSES = arrayListOf("8.8.8.8", "8.8.4.4", "2001:4860:4860::8888", "2001:4860:4860::8844")
    val DNS_QUAD9_ADDRESSES = arrayListOf("9.9.9.9", "149.112.112.112", "2620:fe::fe", "2620:fe::9")
    val DNS_SB_ADDRESSES = arrayListOf("45.11.45.11", "185.222.222.222", "2a09::", "2a11::")
    val DNS_YANDEX_ADDRESSES = arrayListOf("77.88.8.8", "77.88.8.1", "2a02:6b8::feed:0ff", "2a02:6b8:0:1::feed:0ff")

    //minimum list https://serverfault.com/a/304791
    val ROUTED_IP_LIST = arrayListOf(
        "0.0.0.0/5",
        "8.0.0.0/7",
        "11.0.0.0/8",
        "12.0.0.0/6",
        "16.0.0.0/4",
        "32.0.0.0/3",
        "64.0.0.0/2",
        "128.0.0.0/3",
        "160.0.0.0/5",
        "168.0.0.0/6",
        "172.0.0.0/12",
        "172.32.0.0/11",
        "172.64.0.0/10",
        "172.128.0.0/9",
        "173.0.0.0/8",
        "174.0.0.0/7",
        "176.0.0.0/4",
        "192.0.0.0/9",
        "192.128.0.0/11",
        "192.160.0.0/13",
        "192.169.0.0/16",
        "192.170.0.0/15",
        "192.172.0.0/14",
        "192.176.0.0/12",
        "192.192.0.0/10",
        "193.0.0.0/8",
        "194.0.0.0/7",
        "196.0.0.0/6",
        "200.0.0.0/5",
        "208.0.0.0/4",
        "240.0.0.0/4"
    )

    val PRIVATE_IP_LIST = arrayListOf(
        "0.0.0.0/8",
        "10.0.0.0/8",
        "127.0.0.0/8",
        "172.16.0.0/12",
        "192.168.0.0/16",
        "169.254.0.0/16",
        "224.0.0.0/4"
    )

    val GEO_FILES_SOURCES = arrayListOf(
        "Loyalsoldier/v2ray-rules-dat",
        "runetfreedom/russia-v2ray-rules-dat",
        "Chocolate4U/Iran-v2ray-rules"
    )

    val BUILTIN_OUTBOUND_TAGS = setOf(
        TAG_PROXY,
        TAG_DIRECT,
        TAG_BLOCKED,
    )

    val OBSERVATORY_DURATION_PATTERN = Regex("""[1-9]\d*(ms|s|m|h)""")
}
