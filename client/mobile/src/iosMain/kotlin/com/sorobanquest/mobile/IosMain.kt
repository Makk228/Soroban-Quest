@file:OptIn(kotlinx.cinterop.BetaInteropApi::class, kotlinx.cinterop.ExperimentalForeignApi::class)

package com.sorobanquest.mobile

import kotlinx.cinterop.ExportObjCClass
import kotlinx.cinterop.autoreleasepool
import platform.Foundation.NSClassFromString
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDelegateProtocol
import platform.UIKit.UIApplicationMain
import platform.UIKit.UIResponder
import platform.UIKit.UIScene
import platform.UIKit.UISceneConfiguration
import platform.UIKit.UISceneConnectionOptions
import platform.UIKit.UISceneSession
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneDelegateProtocol

fun main() {
    autoreleasepool {
        UIApplicationMain(0, null, null, "SorobanAppDelegate")
    }
}

@ExportObjCClass("SorobanAppDelegate")
private class SorobanAppDelegate @OverrideInit constructor() : UIResponder(), UIApplicationDelegateProtocol {
    override fun application(
        application: UIApplication,
        configurationForConnectingSceneSession: UISceneSession,
        options: UISceneConnectionOptions,
    ): UISceneConfiguration =
        UISceneConfiguration(name = null, sessionRole = configurationForConnectingSceneSession.role).apply {
            delegateClass = NSClassFromString("SorobanSceneDelegate")
        }
}

@ExportObjCClass("SorobanSceneDelegate")
private class SorobanSceneDelegate @OverrideInit constructor() : UIResponder(), UIWindowSceneDelegateProtocol {
    private var mainWindow: UIWindow? = null

    override fun window(): UIWindow? = mainWindow

    override fun setWindow(window: UIWindow?) {
        mainWindow = window
    }

    override fun scene(
        scene: UIScene,
        willConnectToSession: UISceneSession,
        options: UISceneConnectionOptions,
    ) {
        if (scene !is UIWindowScene) return
        mainWindow = UIWindow(windowScene = scene).apply {
            overrideUserInterfaceStyle = UIUserInterfaceStyle.UIUserInterfaceStyleLight
            rootViewController = MainViewController()
            makeKeyAndVisible()
        }
    }
}
