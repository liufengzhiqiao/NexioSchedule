package com.haooz.chedule.data.campus

/** 校园「快递取件」直达目标：菜鸟/淘宝/拼多多身份码与待取快递列表。 */
enum class PickupDestination(
    val key: String,
    val title: String,
    val shortLabel: String,
    val mark: String,
    val displayTitle: String,
    val subtitle: String,
    val isPendingList: Boolean,
    val androidPackage: String,
    val appUris: List<String>,
    val webUri: String,
    val openAppWhenDeepLinkUnavailable: Boolean = false,
    val iosFallbackScheme: String? = null,
) {
    CAINIAO(
        key = "cainiao",
        title = "菜鸟身份码",
        shortLabel = "菜鸟码",
        mark = "菜",
        displayTitle = "菜鸟驿站取件",
        subtitle = "优先打开身份码，失败时进入菜鸟 App",
        isPendingList = false,
        androidPackage = "com.cainiao.wireless",
        appUris = listOf("cainiao://desktop/station_code"),
        webUri = "https://market.m.taobao.com/app/cn-yz/multi-activity/authCode.html?bizEntry=ALIPAY_GUOGUO",
        openAppWhenDeepLinkUnavailable = true,
        iosFallbackScheme = "cainiao://",
    ),
    TAOBAO(
        key = "taobao",
        title = "淘宝身份码",
        shortLabel = "淘宝码",
        mark = "淘",
        displayTitle = "淘宝取件",
        subtitle = "打开淘宝末端取件身份码",
        isPendingList = false,
        androidPackage = "com.taobao.taobao",
        appUris = listOf(
            "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fmarket.m.taobao.com%2Fapp%2Fcn-yz%2Fmulti-activity%2FauthCode.html",
            "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fmarket.m.taobao.com%2Fapp%2Fcn-yz%2Fmulti-activity%2FauthCode.html",
        ),
        webUri = "https://market.m.taobao.com/app/cn-yz/multi-activity/authCode.html",
    ),
    PINDUODUO(
        key = "pinduoduo",
        title = "拼多多身份码",
        shortLabel = "拼多多码",
        mark = "拼",
        displayTitle = "拼多多取件",
        subtitle = "打开多多买菜取件身份码",
        isPendingList = false,
        androidPackage = "com.xunmeng.pinduoduo",
        appUris = listOf(
            "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11&refer_page_name=login&refer_page_sn=10169",
            "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11",
            "pinduoduo://com.xunmeng.pinduoduo/mdkd/package",
        ),
        webUri = "https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0",
    ),
    TAOBAO_PENDING(
        key = "taobao_pending",
        title = "淘宝待取快递",
        shortLabel = "淘宝待取",
        mark = "淘",
        displayTitle = "淘宝待取快递",
        subtitle = "打开淘宝末端驿站待取列表",
        isPendingList = true,
        androidPackage = "com.taobao.taobao",
        appUris = listOf(
            "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome",
            "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome",
        ),
        webUri = "https://pages-fast.m.taobao.com/wow/z/uniapp/1100333/last-mile-fe/m-end-school-tab/home",
    ),
    PINDUODUO_PENDING(
        key = "pinduoduo_pending",
        title = "拼多多待取快递",
        shortLabel = "拼多多待取",
        mark = "拼",
        displayTitle = "拼多多待取快递",
        subtitle = "打开拼多多包裹待取列表",
        isPendingList = true,
        androidPackage = "com.xunmeng.pinduoduo",
        appUris = listOf("pinduoduo://com.xunmeng.pinduoduo/mdkd/package"),
        webUri = "https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0",
    ),
    ;

    companion object {
        fun fromKey(key: String?): PickupDestination? {
            val normalized = key?.trim()?.lowercase() ?: return null
            if (normalized.isEmpty()) return null
            return entries.firstOrNull { it.key.equals(normalized, ignoreCase = true) }
        }

        fun deepLinkUrl(destination: PickupDestination): String =
            "nexioschedule://pickup/${destination.key}"
    }
}
