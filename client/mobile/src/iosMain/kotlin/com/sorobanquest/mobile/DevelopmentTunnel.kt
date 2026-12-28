@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class, kotlinx.cinterop.ExperimentalForeignApi::class)

package com.sorobanquest.mobile

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import kotlin.native.Platform

// The paired Mac can publish a replacement host in this debug app's private cache.
// Never accept a scheme, port, path, arbitrary hostname or public IP from that file.
private val macHost = Regex("""f[cd][0-9a-f]{2}(?::[0-9a-f]{1,4}){0,5}::2""")
private val tunnelUrl = Regex("""http://\[(${macHost.pattern})\]:18086/([0-9a-f]{24})/api/v1""")

private fun hostFile(match: MatchResult): String =
    "${NSHomeDirectory()}/Library/Caches/soroban-host-${match.groupValues[2]}.txt"

private fun readHost(path: String): String? =
    NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)?.trim()?.takeIf(macHost::matches)

internal fun discardOutdatedTunnelHost(launchUrl: String) {
    if (!Platform.isDebugBinary) return
    val match = tunnelUrl.matchEntire(launchUrl) ?: return
    val path = hostFile(match)
    val cached = readHost(path) ?: return
    if (cached != match.groupValues[1]) NSFileManager.defaultManager.removeItemAtPath(path, null)
}

internal actual suspend fun currentServerUrl(configured: String): String {
    if (!Platform.isDebugBinary) return configured
    val match = tunnelUrl.matchEntire(configured) ?: return configured
    val host = withContext(Dispatchers.IO) { readHost(hostFile(match)) } ?: return configured
    return configured.replaceRange(match.groups[1]!!.range, host)
}
