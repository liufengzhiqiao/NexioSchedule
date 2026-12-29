package com.haooz.chedule.data.campus

/** 快递取件平台桥接：由 Android / iOS 宿主在启动时挂载打开、固定快捷方式与复制链接实现。 */
object PickupBridge {
    var open: ((PickupDestination) -> Unit)? = null
    var pinShortcut: ((PickupDestination) -> Unit)? = null
    var copyShortcutUrl: ((String) -> Unit)? = null
    var canPinShortcut: Boolean = false
}
