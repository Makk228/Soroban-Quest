@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.sorobanquest.mobile

import kotlinx.coroutines.runBlocking
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.writeToFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DevelopmentTunnelTest {
    @Test
    fun addressChangesBetweenRequestsWithoutRestartingTheApp() = runBlocking {
        val route = NSUUID().UUIDString.replace("-", "").lowercase().take(24)
        val configured = "http://[fd01:42::2]:18086/$route/api/v1"
        val path = "${NSHomeDirectory()}/Library/Caches/soroban-host-$route.txt"
        val files = NSFileManager.defaultManager
        files.createDirectoryAtPath("${NSHomeDirectory()}/Library/Caches", true, null, null)
        fun publish(host: String) {
            assertTrue(NSString.create(string = host).writeToFile(path, true, NSUTF8StringEncoding, null))
        }

        try {
            assertEquals(configured, currentServerUrl(configured))
            publish("fd02:1:2:3::2")
            assertEquals("http://[fd02:1:2:3::2]:18086/$route/api/v1", currentServerUrl(configured))
            val direct = "http://localhost:18086/$route/api/v1"
            assertEquals(direct, currentServerUrl(direct))
            val otherPort = configured.replace("18086", "8080")
            assertEquals(otherPort, currentServerUrl(otherPort))
            publish("fd03:3::2")
            assertEquals("http://[fd03:3::2]:18086/$route/api/v1", currentServerUrl(configured))
            discardOutdatedTunnelHost(configured)
            assertEquals(configured, currentServerUrl(configured))
            for (host in listOf("127.0.0.1", "2001:db8::2", "fd01::2]:1234/path", "example.com", "")) {
                publish(host)
                assertEquals(configured, currentServerUrl(configured))
            }
        } finally {
            files.removeItemAtPath(path, null)
        }
        Unit
    }
}
