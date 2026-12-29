package com.haooz.chedule.data.campus

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PickupDestinationTest {
    @Test
    fun destinationsMatchContractOrderAndMetadata() {
        assertEquals(
            listOf(
                PickupDestination.CAINIAO,
                PickupDestination.TAOBAO,
                PickupDestination.PINDUODUO,
                PickupDestination.TAOBAO_PENDING,
                PickupDestination.PINDUODUO_PENDING,
            ),
            PickupDestination.entries,
        )

        with(PickupDestination.CAINIAO) {
            assertEquals("cainiao", key)
            assertEquals("菜鸟身份码", title)
            assertEquals("菜鸟码", shortLabel)
            assertEquals("菜", mark)
            assertEquals("菜鸟驿站取件", displayTitle)
            assertEquals("优先打开身份码，失败时进入菜鸟 App", subtitle)
            assertFalse(isPendingList)
            assertEquals("com.cainiao.wireless", androidPackage)
            assertEquals(listOf("cainiao://desktop/station_code"), appUris)
            assertEquals(
                "https://market.m.taobao.com/app/cn-yz/multi-activity/authCode.html?bizEntry=ALIPAY_GUOGUO",
                webUri,
            )
            assertTrue(openAppWhenDeepLinkUnavailable)
            assertEquals("cainiao://", iosFallbackScheme)
        }

        with(PickupDestination.TAOBAO) {
            assertEquals("taobao", key)
            assertEquals("淘宝身份码", title)
            assertEquals("淘宝码", shortLabel)
            assertEquals("淘", mark)
            assertEquals("淘宝取件", displayTitle)
            assertEquals("打开淘宝末端取件身份码", subtitle)
            assertFalse(isPendingList)
            assertEquals("com.taobao.taobao", androidPackage)
            assertEquals(
                listOf(
                    "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fmarket.m.taobao.com%2Fapp%2Fcn-yz%2Fmulti-activity%2FauthCode.html",
                    "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fmarket.m.taobao.com%2Fapp%2Fcn-yz%2Fmulti-activity%2FauthCode.html",
                ),
                appUris,
            )
            assertEquals("https://market.m.taobao.com/app/cn-yz/multi-activity/authCode.html", webUri)
            assertFalse(openAppWhenDeepLinkUnavailable)
            assertNull(iosFallbackScheme)
        }

        with(PickupDestination.PINDUODUO) {
            assertEquals("pinduoduo", key)
            assertEquals("拼多多身份码", title)
            assertEquals("拼多多码", shortLabel)
            assertEquals("拼", mark)
            assertEquals("拼多多取件", displayTitle)
            assertEquals("打开多多买菜取件身份码", subtitle)
            assertFalse(isPendingList)
            assertEquals("com.xunmeng.pinduoduo", androidPackage)
            assertEquals(
                listOf(
                    "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11&refer_page_name=login&refer_page_sn=10169",
                    "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11",
                    "pinduoduo://com.xunmeng.pinduoduo/mdkd/package",
                ),
                appUris,
            )
            assertEquals(
                "https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0",
                webUri,
            )
            assertFalse(openAppWhenDeepLinkUnavailable)
            assertNull(iosFallbackScheme)
        }

        with(PickupDestination.TAOBAO_PENDING) {
            assertEquals("taobao_pending", key)
            assertEquals("淘宝待取快递", title)
            assertEquals("淘宝待取", shortLabel)
            assertEquals("淘", mark)
            assertEquals("淘宝待取快递", displayTitle)
            assertEquals("打开淘宝末端驿站待取列表", subtitle)
            assertTrue(isPendingList)
            assertEquals("com.taobao.taobao", androidPackage)
            assertEquals(
                listOf(
                    "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome",
                    "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome",
                ),
                appUris,
            )
            assertEquals(
                "https://pages-fast.m.taobao.com/wow/z/uniapp/1100333/last-mile-fe/m-end-school-tab/home",
                webUri,
            )
            assertFalse(openAppWhenDeepLinkUnavailable)
            assertNull(iosFallbackScheme)
        }

        with(PickupDestination.PINDUODUO_PENDING) {
            assertEquals("pinduoduo_pending", key)
            assertEquals("拼多多待取快递", title)
            assertEquals("拼多多待取", shortLabel)
            assertEquals("拼", mark)
            assertEquals("拼多多待取快递", displayTitle)
            assertEquals("打开拼多多包裹待取列表", subtitle)
            assertTrue(isPendingList)
            assertEquals("com.xunmeng.pinduoduo", androidPackage)
            assertEquals(listOf("pinduoduo://com.xunmeng.pinduoduo/mdkd/package"), appUris)
            assertEquals(
                "https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0",
                webUri,
            )
            assertFalse(openAppWhenDeepLinkUnavailable)
            assertNull(iosFallbackScheme)
        }
    }

    @Test
    fun fromKeyIsCaseInsensitiveAndDeepLinkMatchesIosScheme() {
        for (dest in PickupDestination.entries) {
            assertEquals(dest, PickupDestination.fromKey(dest.key))
            assertEquals(dest, PickupDestination.fromKey(dest.key.uppercase()))
            assertEquals(dest, PickupDestination.fromKey("  ${dest.key}  "))
            assertEquals("nexioschedule://pickup/${dest.key}", PickupDestination.deepLinkUrl(dest))
        }
        assertNull(PickupDestination.fromKey(null))
        assertNull(PickupDestination.fromKey(""))
        assertNull(PickupDestination.fromKey("   "))
        assertNull(PickupDestination.fromKey("jd"))
    }

    @Test
    fun bridgeDispatchesConfiguredCallbacks() {
        val prevOpen = PickupBridge.open
        val prevPin = PickupBridge.pinShortcut
        val prevCopy = PickupBridge.copyShortcutUrl
        val prevCanPin = PickupBridge.canPinShortcut
        try {
            var opened: PickupDestination? = null
            var pinned: PickupDestination? = null
            var copied: String? = null
            PickupBridge.open = { opened = it }
            PickupBridge.pinShortcut = { pinned = it }
            PickupBridge.copyShortcutUrl = { copied = it }
            PickupBridge.canPinShortcut = true

            PickupBridge.open?.invoke(PickupDestination.CAINIAO)
            PickupBridge.pinShortcut?.invoke(PickupDestination.TAOBAO_PENDING)
            PickupBridge.copyShortcutUrl?.invoke(PickupDestination.deepLinkUrl(PickupDestination.PINDUODUO))

            assertEquals(PickupDestination.CAINIAO, opened)
            assertEquals(PickupDestination.TAOBAO_PENDING, pinned)
            assertEquals("nexioschedule://pickup/pinduoduo", copied)
            assertTrue(PickupBridge.canPinShortcut)
        } finally {
            PickupBridge.open = prevOpen
            PickupBridge.pinShortcut = prevPin
            PickupBridge.copyShortcutUrl = prevCopy
            PickupBridge.canPinShortcut = prevCanPin
        }
    }
}
