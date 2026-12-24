package com.kodokapp.hayolo.adb

object PairingLogic {

    const val LOOPBACK_HOST = "127.0.0.1"

    fun sanitizePairingCode(raw: String): String {
        return raw.filter { it.isDigit() }
    }

    fun resolveEffectivePort(liveMdnsPort: Int, fallbackIntentPort: Int): Int {
        if (liveMdnsPort in 1..65535) return liveMdnsPort
        if (fallbackIntentPort in 1..65535) return fallbackIntentPort
        return -1
    }

    fun normalizeIp(raw: String?): String? {
        val cleaned = raw
            ?.trim()
            ?.substringBefore('%')
            ?.trim()
            ?.lowercase()
        return cleaned?.takeIf { it.isNotEmpty() }
    }

    fun pickMatchingLocalHost(serviceHosts: List<String>, localIps: Set<String>): String? {
        val normalizedLocal = localIps.mapNotNull(::normalizeIp).toSet()
        if (normalizedLocal.isEmpty()) return null

        val matches = serviceHosts
            .mapNotNull(::normalizeIp)
            .filter { it in normalizedLocal }
            .distinct()

        if (matches.isEmpty()) return null

        return matches.sortedWith(
            compareBy<String>(
                { it.contains(':') },
                { it.startsWith("fe80:") },
            ),
        ).first()
    }

    fun buildHostCandidates(preferredHost: String?, preferLoopbackFirst: Boolean): List<String> {
        val cleaned = normalizeIp(preferredHost)

        val result = LinkedHashSet<String>()
        val isLinkLocal = cleaned?.startsWith("fe80:") == true

        if (preferLoopbackFirst) {
            result.add(LOOPBACK_HOST)
            if (cleaned != null && !isLinkLocal) {
                result.add(cleaned)
            }
        } else {
            if (cleaned != null && !isLinkLocal) {
                result.add(cleaned)
            }
            result.add(LOOPBACK_HOST)
        }

        if (cleaned != null && isLinkLocal) {
            result.add(cleaned)
        }

        return result.toList()
    }
}
