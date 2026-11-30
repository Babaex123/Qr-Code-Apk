package com.example.core

import com.example.data.model.CodeFormat
import com.example.data.model.QrContentType
import com.example.data.model.WifiSecurity
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

sealed class PayloadBuildResult {
    data class Success(
        val rawPayload: String,
        val displayTitle: String,
        val subtitle: String,
        val format: CodeFormat,
        val contentType: QrContentType
    ) : PayloadBuildResult()

    data class Error(val message: String) : PayloadBuildResult()
}

data class ParsedCodeInfo(
    val rawContent: String,
    val format: CodeFormat,
    val contentType: QrContentType,
    val displayTitle: String,
    val subtitle: String,
    val fields: List<Pair<String, String>>,
    val actionableUrl: String? = null,
    val securityWarning: String? = null
)

object PayloadCodec {

    fun buildUrlPayload(rawUrl: String): PayloadBuildResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return PayloadBuildResult.Error("Please enter a website URL.")
        }
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:")) {
            return PayloadBuildResult.Error("Unsupported or unsafe URL scheme.")
        }
        val normalized = if (lower.startsWith("http://") || lower.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val host = runCatching { URI(normalized).host }.getOrNull()
        if (host.isNullOrBlank() || !host.contains('.')) {
            return PayloadBuildResult.Error("Enter a valid domain such as example.com.")
        }
        return PayloadBuildResult.Success(
            rawPayload = normalized,
            displayTitle = host.removePrefix("www."),
            subtitle = normalized,
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.URL
        )
    }

    fun buildTextPayload(text: String): PayloadBuildResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return PayloadBuildResult.Error("Please enter some text to encode.")
        }
        if (trimmed.toByteArray(StandardCharsets.UTF_8).size > 2500) {
            return PayloadBuildResult.Error("Text is too long for a reliable QR code (max ~2,500 bytes).")
        }
        val title = trimmed.lineSequence().firstOrNull()?.take(40)?.ifBlank { "Plain Text" } ?: "Plain Text"
        return PayloadBuildResult.Success(
            rawPayload = trimmed,
            displayTitle = title,
            subtitle = "${trimmed.length} characters",
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.TEXT
        )
    }

    fun buildWifiPayload(
        ssid: String,
        password: String,
        security: WifiSecurity,
        hidden: Boolean
    ): PayloadBuildResult {
        val cleanSsid = ssid.trim()
        if (cleanSsid.isEmpty()) {
            return PayloadBuildResult.Error("Network name (SSID) is required.")
        }
        if (cleanSsid.toByteArray(StandardCharsets.UTF_8).size > 32) {
            return PayloadBuildResult.Error("Wi-Fi SSID cannot exceed 32 bytes.")
        }
        if (security != WifiSecurity.NOPASS && password.isEmpty()) {
            return PayloadBuildResult.Error("Enter a password or choose Open (No Password).")
        }
        if (security == WifiSecurity.WPA && password.length < 8) {
            return PayloadBuildResult.Error("WPA/WPA2/WPA3 passwords must be at least 8 characters.")
        }
        val escapedSsid = escapeWifiField(cleanSsid)
        val escapedPass = if (security == WifiSecurity.NOPASS) "" else escapeWifiField(password)
        val hiddenFlag = if (hidden) "true" else "false"
        val payload = "WIFI:T:${security.qrToken};S:$escapedSsid;P:$escapedPass;H:$hiddenFlag;;"
        val secSummary = buildString {
            append(security.label)
            if (hidden) append(" • Hidden")
        }
        return PayloadBuildResult.Success(
            rawPayload = payload,
            displayTitle = cleanSsid,
            subtitle = secSummary,
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.WIFI
        )
    }

    fun buildContactPayload(
        fullName: String,
        phone: String,
        email: String,
        company: String,
        website: String
    ): PayloadBuildResult {
        val cleanName = fullName.trim()
        if (cleanName.isEmpty()) {
            return PayloadBuildResult.Error("Full name is required for a contact card.")
        }
        val cleanEmail = email.trim()
        if (cleanEmail.isNotEmpty() && (!cleanEmail.contains('@') || !cleanEmail.contains('.'))) {
            return PayloadBuildResult.Error("Please enter a valid email address or leave it blank.")
        }
        val cleanPhone = phone.trim()
        val cleanCompany = company.trim()
        val cleanWebsite = website.trim()

        val nameParts = cleanName.split(Regex("\\s+"))
        val firstName = nameParts.firstOrNull().orEmpty()
        val lastName = if (nameParts.size > 1) nameParts.drop(1).joinToString(" ") else ""

        val vcard = buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("N:${escapeVCard(lastName)};${escapeVCard(firstName)};;;")
            appendLine("FN:${escapeVCard(cleanName)}")
            if (cleanCompany.isNotEmpty()) appendLine("ORG:${escapeVCard(cleanCompany)}")
            if (cleanPhone.isNotEmpty()) appendLine("TEL;TYPE=CELL:$cleanPhone")
            if (cleanEmail.isNotEmpty()) appendLine("EMAIL:$cleanEmail")
            if (cleanWebsite.isNotEmpty()) {
                val url = if (cleanWebsite.startsWith("http://") || cleanWebsite.startsWith("https://")) {
                    cleanWebsite
                } else {
                    "https://$cleanWebsite"
                }
                appendLine("URL:$url")
            }
            append("END:VCARD")
        }

        val subtitle = listOf(cleanCompany, cleanPhone, cleanEmail)
            .firstOrNull { it.isNotEmpty() } ?: "vCard Contact"
        return PayloadBuildResult.Success(
            rawPayload = vcard,
            displayTitle = cleanName,
            subtitle = subtitle,
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.CONTACT
        )
    }

    fun buildPhonePayload(phone: String): PayloadBuildResult {
        val cleaned = phone.trim().replace(Regex("[\\s()-]"), "")
        if (cleaned.isEmpty() || !cleaned.matches(Regex("^\\+?[0-9]{4,18}$"))) {
            return PayloadBuildResult.Error("Enter a valid phone number (digits with optional leading +).")
        }
        return PayloadBuildResult.Success(
            rawPayload = "tel:$cleaned",
            displayTitle = phone.trim(),
            subtitle = "Direct phone call",
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.PHONE
        )
    }

    fun buildSmsPayload(phone: String, message: String): PayloadBuildResult {
        val cleaned = phone.trim().replace(Regex("[\\s()-]"), "")
        if (cleaned.isEmpty() || !cleaned.matches(Regex("^\\+?[0-9]{4,18}$"))) {
            return PayloadBuildResult.Error("Enter a valid recipient phone number.")
        }
        val cleanMsg = message.trim()
        return PayloadBuildResult.Success(
            rawPayload = "SMSTO:$cleaned:$cleanMsg",
            displayTitle = phone.trim(),
            subtitle = cleanMsg.ifEmpty { "SMS message" },
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.SMS
        )
    }

    fun buildEmailPayload(address: String, subject: String, body: String): PayloadBuildResult {
        val cleanAddress = address.trim()
        if (cleanAddress.isEmpty() || !cleanAddress.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            return PayloadBuildResult.Error("Enter a valid email address.")
        }
        val params = buildList {
            if (subject.isNotBlank()) add("subject=${urlEncode(subject.trim())}")
            if (body.isNotBlank()) add("body=${urlEncode(body.trim())}")
        }
        val payload = if (params.isEmpty()) {
            "mailto:$cleanAddress"
        } else {
            "mailto:$cleanAddress?${params.joinToString("&")}"
        }
        return PayloadBuildResult.Success(
            rawPayload = payload,
            displayTitle = cleanAddress,
            subtitle = subject.trim().ifEmpty { "Email message" },
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.EMAIL
        )
    }

    fun buildWhatsAppPayload(phone: String, message: String): PayloadBuildResult {
        val digitsOnly = phone.filter { it.isDigit() }
        if (digitsOnly.length < 7 || digitsOnly.length > 15) {
            return PayloadBuildResult.Error("Enter a full international phone number (7–15 digits, including country code).")
        }
        val cleanMsg = message.trim()
        val payload = if (cleanMsg.isEmpty()) {
            "https://wa.me/$digitsOnly"
        } else {
            "https://wa.me/$digitsOnly?text=${urlEncode(cleanMsg)}"
        }
        return PayloadBuildResult.Success(
            rawPayload = payload,
            displayTitle = "+$digitsOnly",
            subtitle = cleanMsg.ifEmpty { "WhatsApp chat link" },
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.WHATSAPP
        )
    }

    fun buildLocationPayload(latitude: String, longitude: String, label: String): PayloadBuildResult {
        val lat = latitude.trim().toDoubleOrNull()
            ?: return PayloadBuildResult.Error("Enter a valid decimal latitude (e.g. 37.4220).")
        val lng = longitude.trim().toDoubleOrNull()
            ?: return PayloadBuildResult.Error("Enter a valid decimal longitude (e.g. -122.0841).")
        if (lat < -90.0 || lat > 90.0) {
            return PayloadBuildResult.Error("Latitude must be between -90 and 90.")
        }
        if (lng < -180.0 || lng > 180.0) {
            return PayloadBuildResult.Error("Longitude must be between -180 and 180.")
        }
        val cleanLabel = label.trim()
        val payload = if (cleanLabel.isEmpty()) {
            "geo:$lat,$lng"
        } else {
            "geo:$lat,$lng?q=$lat,$lng(${urlEncode(cleanLabel)})"
        }
        return PayloadBuildResult.Success(
            rawPayload = payload,
            displayTitle = cleanLabel.ifEmpty { String.format("%.4f, %.4f", lat, lng) },
            subtitle = String.format("%.5f, %.5f", lat, lng),
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.LOCATION
        )
    }

    fun buildCalendarPayload(
        title: String,
        startDate: String,
        startTime: String,
        endDate: String,
        endTime: String,
        location: String,
        description: String
    ): PayloadBuildResult {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return PayloadBuildResult.Error("Event title is required.")
        }
        val formattedStart = normalizeIcalDateTime(startDate, startTime)
            ?: return PayloadBuildResult.Error("Use YYYY-MM-DD for start date and HH:MM for start time.")
        val formattedEnd = normalizeIcalDateTime(
            endDate.ifBlank { startDate },
            endTime.ifBlank { startTime }
        ) ?: return PayloadBuildResult.Error("Use YYYY-MM-DD for end date and HH:MM for end time.")

        val payload = buildString {
            appendLine("BEGIN:VEVENT")
            appendLine("SUMMARY:${escapeVCard(cleanTitle)}")
            appendLine("DTSTART:$formattedStart")
            appendLine("DTEND:$formattedEnd")
            if (location.isNotBlank()) appendLine("LOCATION:${escapeVCard(location.trim())}")
            if (description.isNotBlank()) appendLine("DESCRIPTION:${escapeVCard(description.trim())}")
            append("END:VEVENT")
        }
        return PayloadBuildResult.Success(
            rawPayload = payload,
            displayTitle = cleanTitle,
            subtitle = "${startDate.trim()} ${startTime.trim()}".trim(),
            format = CodeFormat.QR_CODE,
            contentType = QrContentType.CALENDAR
        )
    }

    fun buildBarcodePayload(format: CodeFormat, rawInput: String): PayloadBuildResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return PayloadBuildResult.Error("Enter data for the ${format.displayName} barcode.")
        }

        val normalized: String = when (format) {
            CodeFormat.QR_CODE -> trimmed
            CodeFormat.EAN_13 -> {
                if (!trimmed.all { it.isDigit() }) {
                    return PayloadBuildResult.Error("EAN-13 must contain numeric digits only.")
                }
                when (trimmed.length) {
                    12 -> trimmed + computeGs1CheckDigit(trimmed)
                    13 -> {
                        val expected = computeGs1CheckDigit(trimmed.substring(0, 12))
                        if (trimmed.last().digitToInt() != expected) {
                            return PayloadBuildResult.Error("Invalid EAN-13 check digit. Expected $expected as the 13th digit.")
                        }
                        trimmed
                    }
                    else -> return PayloadBuildResult.Error("EAN-13 requires 12 digits (auto check digit) or 13 digits.")
                }
            }
            CodeFormat.EAN_8 -> {
                if (!trimmed.all { it.isDigit() }) {
                    return PayloadBuildResult.Error("EAN-8 must contain numeric digits only.")
                }
                when (trimmed.length) {
                    7 -> trimmed + computeGs1CheckDigit(trimmed)
                    8 -> {
                        val expected = computeGs1CheckDigit(trimmed.substring(0, 7))
                        if (trimmed.last().digitToInt() != expected) {
                            return PayloadBuildResult.Error("Invalid EAN-8 check digit. Expected $expected as the 8th digit.")
                        }
                        trimmed
                    }
                    else -> return PayloadBuildResult.Error("EAN-8 requires 7 digits (auto check digit) or 8 digits.")
                }
            }
            CodeFormat.UPC_A -> {
                if (!trimmed.all { it.isDigit() }) {
                    return PayloadBuildResult.Error("UPC-A must contain numeric digits only.")
                }
                when (trimmed.length) {
                    11 -> trimmed + computeGs1CheckDigit(trimmed)
                    12 -> {
                        val expected = computeGs1CheckDigit(trimmed.substring(0, 11))
                        if (trimmed.last().digitToInt() != expected) {
                            return PayloadBuildResult.Error("Invalid UPC-A check digit. Expected $expected as the 12th digit.")
                        }
                        trimmed
                    }
                    else -> return PayloadBuildResult.Error("UPC-A requires 11 digits (auto check digit) or 12 digits.")
                }
            }
            CodeFormat.UPC_E -> {
                if (!trimmed.all { it.isDigit() } || (trimmed.length != 7 && trimmed.length != 8)) {
                    return PayloadBuildResult.Error("UPC-E requires 7 or 8 numeric digits starting with 0 or 1.")
                }
                if (trimmed.first() != '0' && trimmed.first() != '1') {
                    return PayloadBuildResult.Error("UPC-E must start with 0 or 1.")
                }
                trimmed
            }
            CodeFormat.CODE_128 -> {
                if (trimmed.any { it.code < 32 || it.code > 126 }) {
                    return PayloadBuildResult.Error("Code 128 supports standard printable ASCII characters.")
                }
                if (trimmed.length > 80) {
                    return PayloadBuildResult.Error("Keep Code 128 under 80 characters for reliable scanning.")
                }
                trimmed
            }
            CodeFormat.CODE_39 -> {
                val upper = trimmed.uppercase()
                val allowed = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-. \$/+%"
                if (upper.any { it !in allowed }) {
                    return PayloadBuildResult.Error("Code 39 allows A–Z, 0–9, space, and - . $ / + %.")
                }
                if (upper.length > 48) {
                    return PayloadBuildResult.Error("Keep Code 39 under 48 characters for reliable scanning.")
                }
                upper
            }
            CodeFormat.ITF -> {
                if (!trimmed.all { it.isDigit() }) {
                    return PayloadBuildResult.Error("ITF must contain numeric digits only.")
                }
                if (trimmed.length < 2 || trimmed.length % 2 != 0) {
                    return PayloadBuildResult.Error("ITF requires an even number of digits (at least 2).")
                }
                trimmed
            }
            CodeFormat.PDF_417, CodeFormat.DATA_MATRIX, CodeFormat.AZTEC -> {
                if (trimmed.length > 1200) {
                    return PayloadBuildResult.Error("${format.displayName} input is too large.")
                }
                trimmed
            }
        }

        return PayloadBuildResult.Success(
            rawPayload = normalized,
            displayTitle = normalized.take(36),
            subtitle = format.displayName,
            format = format,
            contentType = QrContentType.BARCODE
        )
    }

    fun parseScannedContent(rawValue: String, format: CodeFormat): ParsedCodeInfo {
        val raw = rawValue.trim()
        if (format != CodeFormat.QR_CODE) {
            return ParsedCodeInfo(
                rawContent = raw,
                format = format,
                contentType = QrContentType.BARCODE,
                displayTitle = raw.take(36).ifEmpty { format.displayName },
                subtitle = format.displayName,
                fields = listOf(
                    "Format" to format.displayName,
                    "Value" to raw
                )
            )
        }

        val lower = raw.lowercase()
        return when {
            raw.startsWith("WIFI:", ignoreCase = true) -> parseWifi(raw, format)
            raw.startsWith("BEGIN:VCARD", ignoreCase = true) -> parseVCard(raw, format)
            raw.startsWith("BEGIN:VEVENT", ignoreCase = true) -> parseCalendar(raw, format)
            lower.startsWith("https://wa.me/") || lower.startsWith("http://wa.me/") -> parseWhatsApp(raw, format)
            lower.startsWith("http://") || lower.startsWith("https://") -> parseUrl(raw, format)
            lower.startsWith("mailto:") -> parseEmail(raw, format)
            lower.startsWith("tel:") -> parsePhone(raw, format)
            lower.startsWith("smsto:") || lower.startsWith("sms:") -> parseSms(raw, format)
            lower.startsWith("geo:") -> parseGeo(raw, format)
            else -> {
                val suspicious = detectSuspiciousScheme(raw)
                ParsedCodeInfo(
                    rawContent = raw,
                    format = format,
                    contentType = QrContentType.TEXT,
                    displayTitle = raw.lineSequence().firstOrNull()?.take(40)?.ifBlank { "Plain Text" } ?: "Plain Text",
                    subtitle = "${raw.length} characters",
                    fields = listOf("Content" to raw),
                    securityWarning = suspicious
                )
            }
        }
    }

    private fun parseWifi(raw: String, format: CodeFormat): ParsedCodeInfo {
        val body = raw.substringAfter(":", "")
        val ssid = extractWifiToken(body, "S").ifEmpty { "Unnamed Network" }
        val security = extractWifiToken(body, "T").ifEmpty { "Open" }
        val password = extractWifiToken(body, "P")
        val hidden = extractWifiToken(body, "H").equals("true", ignoreCase = true)
        val fields = buildList {
            add("Network (SSID)" to ssid)
            add("Security" to security)
            if (password.isNotEmpty()) add("Password" to password)
            add("Hidden Network" to if (hidden) "Yes" else "No")
        }
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.WIFI,
            displayTitle = ssid,
            subtitle = "Wi-Fi • $security",
            fields = fields
        )
    }

    private fun parseVCard(raw: String, format: CodeFormat): ParsedCodeInfo {
        val lines = raw.lines()
        val fn = lines.firstOrNull { it.startsWith("FN:", true) }?.substringAfter(":")?.trim().orEmpty()
        val tel = lines.firstOrNull { it.startsWith("TEL", true) }?.substringAfter(":")?.trim().orEmpty()
        val email = lines.firstOrNull { it.startsWith("EMAIL", true) }?.substringAfter(":")?.trim().orEmpty()
        val org = lines.firstOrNull { it.startsWith("ORG", true) }?.substringAfter(":")?.trim().orEmpty()
        val url = lines.firstOrNull { it.startsWith("URL", true) }?.substringAfter(":")?.trim().orEmpty()
        val fields = buildList {
            if (fn.isNotEmpty()) add("Full Name" to fn)
            if (tel.isNotEmpty()) add("Phone" to tel)
            if (email.isNotEmpty()) add("Email" to email)
            if (org.isNotEmpty()) add("Company" to org)
            if (url.isNotEmpty()) add("Website" to url)
        }.ifEmpty { listOf("vCard" to raw) }
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.CONTACT,
            displayTitle = fn.ifEmpty { "Contact Card" },
            subtitle = listOf(org, tel, email).firstOrNull { it.isNotEmpty() } ?: "vCard Contact",
            fields = fields,
            actionableUrl = url.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        )
    }

    private fun parseCalendar(raw: String, format: CodeFormat): ParsedCodeInfo {
        val lines = raw.lines()
        val summary = lines.firstOrNull { it.startsWith("SUMMARY:", true) }?.substringAfter(":")?.trim().orEmpty()
        val start = lines.firstOrNull { it.startsWith("DTSTART", true) }?.substringAfter(":")?.trim().orEmpty()
        val end = lines.firstOrNull { it.startsWith("DTEND", true) }?.substringAfter(":")?.trim().orEmpty()
        val location = lines.firstOrNull { it.startsWith("LOCATION:", true) }?.substringAfter(":")?.trim().orEmpty()
        val desc = lines.firstOrNull { it.startsWith("DESCRIPTION:", true) }?.substringAfter(":")?.trim().orEmpty()
        val fields = buildList {
            if (summary.isNotEmpty()) add("Event" to summary)
            if (start.isNotEmpty()) add("Starts" to start)
            if (end.isNotEmpty()) add("Ends" to end)
            if (location.isNotEmpty()) add("Location" to location)
            if (desc.isNotEmpty()) add("Notes" to desc)
        }
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.CALENDAR,
            displayTitle = summary.ifEmpty { "Calendar Event" },
            subtitle = start.ifEmpty { "iCalendar Event" },
            fields = fields
        )
    }

    private fun parseWhatsApp(raw: String, format: CodeFormat): ParsedCodeInfo {
        val phone = raw.substringAfter("wa.me/", "").substringBefore("?")
        val msg = raw.substringAfter("text=", "").takeIf { raw.contains("text=") }
        val fields = buildList {
            add("WhatsApp Number" to if (phone.isNotEmpty()) "+$phone" else raw)
            if (!msg.isNullOrBlank()) add("Message" to msg)
            add("Link" to raw)
        }
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.WHATSAPP,
            displayTitle = if (phone.isNotEmpty()) "+$phone" else "WhatsApp Chat",
            subtitle = "WhatsApp chat link",
            fields = fields,
            actionableUrl = raw
        )
    }

    private fun parseUrl(raw: String, format: CodeFormat): ParsedCodeInfo {
        val uri = runCatching { URI(raw) }.getOrNull()
        val host = uri?.host ?: raw
        val warning = inspectUrlSafety(raw, host)
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.URL,
            displayTitle = host.removePrefix("www."),
            subtitle = raw,
            fields = buildList {
                add("Domain" to host)
                add("Protocol" to (uri?.scheme?.uppercase() ?: "URL"))
                add("Full URL" to raw)
            },
            actionableUrl = raw,
            securityWarning = warning
        )
    }

    private fun parseEmail(raw: String, format: CodeFormat): ParsedCodeInfo {
        val after = raw.substringAfter(":", "")
        val addr = after.substringBefore("?")
        val query = after.substringAfter("?", "")
        val fields = buildList {
            add("Email" to addr)
            if (query.isNotEmpty()) add("Parameters" to query)
        }
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.EMAIL,
            displayTitle = addr.ifEmpty { "Email" },
            subtitle = "Email address",
            fields = fields,
            actionableUrl = raw
        )
    }

    private fun parsePhone(raw: String, format: CodeFormat): ParsedCodeInfo {
        val number = raw.substringAfter(":", raw)
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.PHONE,
            displayTitle = number,
            subtitle = "Phone number",
            fields = listOf("Phone Number" to number),
            actionableUrl = raw
        )
    }

    private fun parseSms(raw: String, format: CodeFormat): ParsedCodeInfo {
        val body = raw.substringAfter(":", "")
        val parts = body.split(":", limit = 2)
        val phone = parts.firstOrNull().orEmpty()
        val msg = parts.getOrNull(1).orEmpty()
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.SMS,
            displayTitle = phone.ifEmpty { "SMS Message" },
            subtitle = msg.ifEmpty { "SMS recipient" },
            fields = buildList {
                if (phone.isNotEmpty()) add("Recipient" to phone)
                if (msg.isNotEmpty()) add("Message" to msg)
            }
        )
    }

    private fun parseGeo(raw: String, format: CodeFormat): ParsedCodeInfo {
        val coords = raw.substringAfter(":", "").substringBefore("?")
        return ParsedCodeInfo(
            rawContent = raw,
            format = format,
            contentType = QrContentType.LOCATION,
            displayTitle = coords.ifEmpty { "Location" },
            subtitle = "Geographic coordinates",
            fields = listOf("Coordinates" to coords, "URI" to raw),
            actionableUrl = raw
        )
    }

    private fun inspectUrlSafety(url: String, host: String): String? {
        val lower = url.lowercase()
        return when {
            lower.startsWith("http://") ->
                "Unencrypted HTTP link. Verify the destination domain before opening."
            host.contains("xn--", ignoreCase = true) ->
                "Internationalized Punycode domain detected. Inspect carefully before opening."
            host.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")) ->
                "Direct IP address link detected. Proceed only if you trust this source."
            url.contains("@") ->
                "URL contains '@' credentials syntax, which can mask the true destination."
            else -> null
        }
    }

    private fun detectSuspiciousScheme(raw: String): String? {
        val lower = raw.lowercase()
        return if (
            lower.startsWith("javascript:") ||
            lower.startsWith("intent:") ||
            lower.startsWith("data:") ||
            lower.startsWith("file:")
        ) {
            "Potentially unsafe executable URI scheme detected. Blocked from automatic execution."
        } else {
            null
        }
    }

    fun computeGs1CheckDigit(digits: String): Int {
        var sum = 0
        val reversed = digits.reversed()
        for (i in reversed.indices) {
            val d = reversed[i].digitToInt()
            sum += if (i % 2 == 0) d * 3 else d
        }
        return (10 - (sum % 10)) % 10
    }

    private fun escapeWifiField(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
            .replace("\"", "\\\"")
    }

    private fun extractWifiToken(body: String, key: String): String {
        val regex = Regex("(?i)$key:((?:\\\\.|[^;])*)")
        val match = regex.find(body)?.groupValues?.getOrNull(1) ?: return ""
        return match
            .replace("\\;", ";")
            .replace("\\,", ",")
            .replace("\\:", ":")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }

    private fun escapeVCard(value: String): String =
        value.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString()).replace("+", "%20")

    private fun normalizeIcalDateTime(date: String, time: String): String? {
        val d = date.trim().replace("-", "")
        val t = time.trim().replace(":", "")
        if (d.length != 8 || !d.all { it.isDigit() }) return null
        val normalizedTime = when {
            t.isEmpty() -> "090000"
            t.length == 4 && t.all { it.isDigit() } -> "${t}00"
            t.length == 6 && t.all { it.isDigit() } -> t
            else -> return null
        }
        return "${d}T$normalizedTime"
    }
}
