package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Primary Obsidian & Electric Cyan / Luminous Violet IDE Palette
val ObsidianBg = Color(0xFF0B1020)
val ObsidianSurface = Color(0xFF11182E)
val ObsidianSurfaceHigh = Color(0xFF18223E)
val ObsidianSurfaceBright = Color(0xFF212E52)
val ObsidianOutline = Color(0xFF2B3B66)

val ElectricCyan = Color(0xFF38BDF8)
val ElectricCyanDark = Color(0xFF0284C7)
val CyanContainerDark = Color(0xFF0A2E4D)
val OnCyanContainerDark = Color(0xFFBAE6FD)

val LuminousViolet = Color(0xFFA855F7)
val VioletContainerDark = Color(0xFF321657)
val OnVioletContainerDark = Color(0xFFE9D5FF)

val EmeraldAccent = Color(0xFF34D399)
val EmeraldContainerDark = Color(0xFF093B2C)
val AmberNotice = Color(0xFFFBBF24)
val AmberContainerDark = Color(0xFF3F2B07)
val CoralError = Color(0xFFFB7185)

val TextPrimaryDark = Color(0xFFE2E8F0)
val TextSecondaryDark = Color(0xFF94A3B8)

// Daylight IDE Palette
val DaylightBg = Color(0xFFF4F7FB)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightSurfaceHigh = Color(0xFFE9EFF8)
val DaylightOutline = Color(0xFFCBD5E1)
val DaylightTextPrimary = Color(0xFF0F172A)
val DaylightTextSecondary = Color(0xFF475569)

@Immutable
data class IdeSyntaxColors(
  val editorBackground: Color,
  val gutterBackground: Color,
  val gutterText: Color,
  val activeLineHighlight: Color,
  val ghostText: Color,
  val ghostPillBg: Color,
  val keyword: Color,
  val stringLiteral: Color,
  val comment: Color,
  val annotation: Color,
  val numberLiteral: Color,
  val typeReference: Color,
  val connectedBadge: Color,
  val connectedBadgeBg: Color,
  val noticeBannerBg: Color,
  val noticeBannerText: Color,
)

val DarkIdeSyntaxColors =
  IdeSyntaxColors(
    editorBackground = Color(0xFF090D1A),
    gutterBackground = Color(0xFF0D1326),
    gutterText = Color(0xFF52638A),
    activeLineHighlight = Color(0xFF151F3A),
    ghostText = Color(0x9E7DD3FC),
    ghostPillBg = Color(0xFF122B49),
    keyword = Color(0xFFC084FC),
    stringLiteral = Color(0xFF6EE7B7),
    comment = Color(0xFF64748B),
    annotation = Color(0xFFFBBF24),
    numberLiteral = Color(0xFFF472B6),
    typeReference = Color(0xFF38BDF8),
    connectedBadge = Color(0xFF34D399),
    connectedBadgeBg = Color(0xFF093B2C),
    noticeBannerBg = Color(0xFF2B2110),
    noticeBannerText = Color(0xFFFDE68A),
  )

val LightIdeSyntaxColors =
  IdeSyntaxColors(
    editorBackground = Color(0xFFF8FAFC),
    gutterBackground = Color(0xFFEEF2F8),
    gutterText = Color(0xFF64748B),
    activeLineHighlight = Color(0xFFE0F2FE),
    ghostText = Color(0x990284C7),
    ghostPillBg = Color(0xFFE0F2FE),
    keyword = Color(0xFF7E22CE),
    stringLiteral = Color(0xFF047857),
    comment = Color(0xFF64748B),
    annotation = Color(0xFFB45309),
    numberLiteral = Color(0xFFBE185D),
    typeReference = Color(0xFF0369A1),
    connectedBadge = Color(0xFF059669),
    connectedBadgeBg = Color(0xFFD1FAE5),
    noticeBannerBg = Color(0xFFFEF3C7),
    noticeBannerText = Color(0xFF92400E),
  )
