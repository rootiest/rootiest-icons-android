package dev.rootiest.icons.core

import kotlinx.serialization.Serializable
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// Colors: a port of render-icon.py's recolor, icon_recolored, emblem_recolored, shades, oklch_of and the auto
// variant's shifted, mode_pair and auto_shades, and the generator's oklch(), so a recolored SVG here is what
// `render-rootiest-icons <icon> --color ...` writes.

// A color option's value: a category or status state (kind "cat", value the category, label as typed), a hex color
// (kind "hex", value "#rrggbb", label the hex, or "brand" for a Simple Icons brand color), or a pair for the auto
// variant (kind "pair", value the "#rrggbb" for dark backgrounds, light the one for light backgrounds, label
// "rrggbb/rrggbb").
data class ColorSpec(val kind: String, val value: String, val label: String = value, val light: String? = null) {
    val isCategory get() = kind == "cat"
    val isPair get() = kind == "pair"
}

// --morph-color's "own": the morph target's own emblem color.
val OWN_COLOR = ColorSpec("own", "own")

// render-icon.py morph_colors(): the morph target's color options, the icon's (o) with --morph-color and
// --morph-tone2-color over them: its emblem in that color (OWN_COLOR: the target's own), its second tone in that one.
// The logo keeps the icon's colors, as it does not morph. emblem: the icon is an emblem alone. Empty when none are left.
fun morphColors(o: ColorOptions, emblem: Boolean, color: ColorSpec?, tone2: ColorSpec?): ColorOptions {
    var t = o
    if (color?.kind == "own") {
        val logo = if (!emblem && t.color != null) t.logo ?: t.color else t.logo
        t = ColorOptions(logo = logo)
    } else if (color != null) t = t.copy(emblem = color)
    if (tone2 != null) t = t.copy(tone2 = tone2)
    return t
}

// The constants a hex color's shades take, from index.json. autoShift: the auto variant's move in OKLCH lightness for
// one color (render-icon.py AUTO_SHIFT); emblemShare and emblemCutLift: the dark-background emblem's chroma cap and
// the lift for what it cuts (make-emblem-icons.py EMBLEM_SHARE, EMBLEM_CUT_LIFT). An older index.json lacks them.
@Serializable
data class HexShades(
    val emblemLift: Double, val emblemC: Double, val tone2Dark: List<Double>, val tone2Light: List<Double>,
    val autoShift: Double = 0.07, val emblemShare: Double = 0.75, val emblemCutLift: Double = 1.25,
)

// index.json's colors: each category's shades ({Accent, Emblem, Emblem2}: [dark, light]) and the states' categories.
@Serializable
data class Colors(
    val categories: Map<String, Map<String, List<String>>>,
    val states: Map<String, String>,
    val hex: HexShades,
)

// The color options of a render: one color for the whole icon, and each part's over it.
data class ColorOptions(
    val color: ColorSpec? = null,
    val logo: ColorSpec? = null,
    val emblem: ColorSpec? = null,
    val tone2: ColorSpec? = null,
) {
    val any get() = color != null || logo != null || emblem != null || tone2 != null

    // Without the pairs, which only the auto variant takes.
    fun withoutPairs() = ColorOptions(color?.takeIf { !it.isPair }, logo?.takeIf { !it.isPair }, emblem?.takeIf { !it.isPair },
        tone2?.takeIf { !it.isPair })
}

private val HEX_RE = Regex("#[0-9a-fA-F]{3,8}\\b")
private val PROP_RE = Regex("((?:fill|stroke|stop-color|flood-color|color)\\s*(?:=\\s*\"|:\\s*))#[0-9a-fA-F]{3,8}\\b")

// The generator's oklch(): #rrggbb for an OKLCH color, lowering the chroma until it fits sRGB.
fun oklch(L: Double, chroma: Double, H: Double): String {
    fun gamma(c: Double) = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055
    var C = chroma
    while (true) {
        val a = C * cos(Math.toRadians(H))
        val b = C * sin(Math.toRadians(H))
        val l = (L + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (L - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (L - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        val rgb = listOf(
            4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
            -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
            -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s,
        )
        if (rgb.all { it in -0.001..1.001 } || C <= 0) {
            return "#" + rgb.joinToString("") { pyRound(gamma(min(max(it, 0.0), 1.0)) * 255).toString(16).padStart(2, '0') }
        }
        C -= 0.002
    }
}

// render-icon.py oklch_of(): (L, C, H) of a #rrggbb color.
fun oklchOf(hex: String): Triple<Double, Double, Double> {
    fun linear(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    val (r, g, b) = listOf(1, 3, 5).map { linear(hex.substring(it, it + 2).toInt(16) / 255.0) }
    val l = (0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b).pow(1.0 / 3)
    val m = (0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b).pow(1.0 / 3)
    val s = (0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b).pow(1.0 / 3)
    val L = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
    val A = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
    val B = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
    return Triple(L, hypot(A, B), pyMod(Math.toDegrees(atan2(B, A)), 360.0))
}

// render-icon.py color_spec(): a category, a status state, a hex color (the # optional) or a pair of hex colors,
// dark/light (for the auto variant); null when it is none.
fun colorSpec(colors: Colors, text: String, hexOnly: Boolean = false): ColorSpec? {
    val t = text.trim().lowercase()
    fun full(h: String) = if (h.length == 6) h else h.map { c -> "$c$c" }.joinToString("")
    Regex("^#?([0-9a-f]{3}|[0-9a-f]{6})/#?([0-9a-f]{3}|[0-9a-f]{6})$").find(t)?.let {
        val (d, l) = it.destructured.let { (a, b) -> full(a) to full(b) }
        return ColorSpec("pair", "#$d", "$d/$l", "#$l")
    }
    if (!hexOnly && t in colors.categories) return ColorSpec("cat", t, t)
    if (!hexOnly) colors.states[t]?.let { return ColorSpec("cat", it, t) }
    val m = Regex("^#?([0-9a-f]{3}|[0-9a-f]{6})$").find(t) ?: return null
    val h = m.groupValues[1].let { if (it.length == 6) it else it.map { c -> "$c$c" }.joinToString("") }
    return ColorSpec("hex", "#$h")
}

// make-emblem-icons.py emblem_on_dark(): the emblem on dark backgrounds for a logo of OKLCH (L, C, H), a paler tint of it.
fun emblemOnDark(x: HexShades, L: Double, C: Double, H: Double): String {
    val lit = min(L + x.emblemLift, 0.95)
    val full = oklch(lit, x.emblemC, H)
    val reach = oklchOf(full).second
    val cap = x.emblemShare * C
    return if (reach <= cap) full else oklch(min(lit + x.emblemCutLift * (reach - cap), 0.95), cap, H)
}

// render-icon.py shades(): {Accent, Emblem, Emblem2}: [dark, light] from one color.
fun shades(colors: Colors, spec: ColorSpec): Map<String, List<String>> {
    if (spec.isCategory) return colors.categories.getValue(spec.value)
    val (L, C, H) = oklchOf(spec.value)
    val x = colors.hex
    return mapOf(
        "Accent" to listOf(spec.value, spec.value),
        "Emblem" to listOf(emblemOnDark(x, L, C, H), oklch(max(L - x.emblemLift - 0.02, 0.2), min(x.emblemC, C), H)),
        "Emblem2" to listOf(oklch(x.tone2Dark[0], min(x.tone2Dark[1], C), H), oklch(x.tone2Light[0], min(x.tone2Light[1], C), H)),
    )
}

// render-icon.py recolor(): every hex color becomes main, except on tone-2 parts, which take tone2 (null: unchanged).
fun recolor(svg: String, main: String?, tone2: String?): String {
    val styled = Regex("(<style[^>]*>)([\\s\\S]*?)(</style>)").replace(svg) { m ->
        m.groupValues[1] + Regex("([^{}]+)\\{([^{}]*)\\}").replace(m.groupValues[2]) { r ->
            val color = if ("Emblem2" in r.groupValues[1]) tone2 else main
            if (color == null) r.value else r.groupValues[1] + "{" + HEX_RE.replace(r.groupValues[2]) { color } + "}"
        } + m.groupValues[3]
    }
    return Regex("<[a-zA-Z][^>]*>").replace(styled) { m ->
        val color = if ("data-tone=\"2\"" in m.value || "Emblem2" in m.value) tone2 else main
        if (color == null) m.value else PROP_RE.replace(m.value) { it.groupValues[1] + color }
    }
}

// render-icon.py shifted(): a color dl lighter (negative: deeper) in OKLCH lightness, its chroma and hue kept.
fun shifted(hex: String, dl: Double): String {
    val (L, C, H) = oklchOf(hex)
    return oklch(min(max(L + dl, 0.2), 0.95), C, H)
}

// render-icon.py mode_pair(): one option's color for dark and for light backgrounds, [dark, light]: a pair as given, a
// category's logo color or a hex color moved autoShift each way (one that already switches, accent or neutral, as it
// is).
fun modePair(colors: Colors, spec: ColorSpec): List<String> {
    if (spec.isPair) return listOf(spec.value, spec.light!!)
    if (spec.isCategory) shades(colors, spec).getValue("Accent").let { if (it[0] != it[1]) return it }  // accent, neutral
    val one = if (spec.isCategory) shades(colors, spec).getValue("Accent")[0] else spec.value
    return listOf(shifted(one, colors.hex.autoShift), shifted(one, -colors.hex.autoShift))
}

// render-icon.py auto_shades(): shades() for the auto variant. A pair is the logo as given, the emblem and tone 2 from
// each side; one color is its color-variant family with the logo and emblem moved autoShift lighter for dark
// backgrounds and deeper for light ones (one that already switches, neutral, stays as it is).
fun autoShades(colors: Colors, spec: ColorSpec): Map<String, List<String>> {
    if (spec.isPair) {
        val d = shades(colors, ColorSpec("hex", spec.value))
        val l = shades(colors, ColorSpec("hex", spec.light!!))
        return d.keys.associateWith { listOf(d.getValue(it)[0], l.getValue(it)[1]) }
    }
    val s = shades(colors, spec)
    val a = s.getValue("Accent")
    if (a[0] != a[1]) return s
    val k = colors.hex.autoShift
    val e = s.getValue("Emblem")
    return linkedMapOf(
        "Accent" to listOf(shifted(a[0], k), shifted(a[1], -k)),
        "Emblem" to listOf(shifted(e[0], k), shifted(e[1], -k)),
        "Emblem2" to s.getValue("Emblem2"),
    )
}

// A tone-2 option's [dark, light]: a pair as given, a hex color in both.
private fun tone2Pair(spec: ColorSpec) = if (spec.isPair) listOf(spec.value, spec.light!!) else listOf(spec.value, spec.value)

// render-icon.py icon_parts(): {class: [dark, light]} from the options. In the auto variant each part takes its dark
// and light colors from autoShades() and modePair().
fun iconParts(colors: Colors, o: ColorOptions, variant: String = "color"): Map<String, List<String>> {
    val parts = LinkedHashMap<String, List<String>>()
    if (variant == "auto") {
        o.color?.let { parts.putAll(autoShades(colors, it)) }
        o.logo?.let { parts["Accent"] = autoShades(colors, it).getValue("Accent") }
        o.emblem?.let {
            // a category emblem is its own tints; a hex one, or a pair, is the color itself, moved or as given
            parts["Emblem"] = if (it.isCategory) autoShades(colors, it).getValue("Emblem") else modePair(colors, it)
            parts["Emblem2"] = autoShades(colors, it).getValue("Emblem2")
        }
        o.tone2?.let { parts["Emblem2"] = tone2Pair(it) }
        return parts
    }
    o.color?.let { parts.putAll(shades(colors, it)) }
    o.logo?.let { parts["Accent"] = shades(colors, it).getValue("Accent") }
    o.emblem?.let {
        val s = shades(colors, it)
        parts["Emblem"] = if (it.isCategory) s.getValue("Emblem") else listOf(it.value, it.value)
        parts["Emblem2"] = s.getValue("Emblem2")
    }
    o.tone2?.let { parts["Emblem2"] = listOf(it.value, it.value) }
    return parts
}

// render-icon.py icon_recolored(): the icon-colors block rewritten for these colors.
fun iconRecolored(colors: Colors, text: String, o: ColorOptions, variant: String = "color"): String {
    val m = SCHEME_BLOCK.find(text) ?: return text
    val css = m.groupValues[2]
    val media = Regex("@media \\(prefers-color-scheme: light\\)\\{([\\s\\S]*)\\}").find(css)
    val baseCss = if (media != null) css.substring(0, media.range.first) else css
    fun rules(s: String) = LinkedHashMap<String, String>().apply {
        Regex("\\.ColorScheme-(\\w+)\\{color:(#[0-9a-fA-F]+)\\}").findAll(s).forEach { put(it.groupValues[1], it.groupValues[2]) }
    }
    val base = rules(baseCss)
    val light = if (media != null) rules(media.groupValues[1]) else LinkedHashMap()
    for ((cls, pair) in iconParts(colors, o, variant)) {
        if (cls !in base) continue
        base[cls] = pair[0]
        if (pair[1] != pair[0]) light[cls] = pair[1] else light.remove(cls)
    }
    val order = listOf("Accent", "Emblem", "Emblem2").filter { it in base }
    var out = order.joinToString("") { ".ColorScheme-$it{color:${base[it]}}" }
    if (light.isNotEmpty()) {
        out += "@media (prefers-color-scheme: light){" +
            order.filter { it in light }.joinToString("") { ".ColorScheme-$it{color:${light[it]}}" } + "}"
    }
    val start = m.groups[2]!!.range.first
    val indent = css.takeWhile { it.isWhitespace() }
    val tail = css.takeLastWhile { it.isWhitespace() }
    return text.substring(0, start) + indent + out + tail + text.substring(start + css.length)
}

// render-icon.py emblem_recolored(): the emblem in one color, its tone-2 parts in another (or as they are). In the auto
// variant (text: the emblem's own file), a dark and a light version joined (autoSvg): the emblem in modePair()'s
// colors (white and black without one), its tone-2 parts in the color's tone 2 (or the tone-2 option's), the other end.
fun emblemRecolored(colors: Colors, text: String, o: ColorOptions, variant: String = "color"): String {
    val spec = o.emblem ?: o.color
    if (variant == "auto") {
        val mono = MONO.getValue("dark") to MONO.getValue("light")
        val main = spec?.let { modePair(colors, it) } ?: listOf(mono.first.first, mono.second.first)
        val tone2 = o.tone2?.let(::tone2Pair) ?: spec?.let { autoShades(colors, it).getValue("Emblem2") }
            ?: listOf(mono.first.second, mono.second.second)
        return autoSvg(recolor(text, main[0], tone2[0]), recolor(text, main[1], tone2[1]))
    }
    val main = spec?.let { if (it.isCategory) shades(colors, it).getValue("Accent")[0] else it.value }
    return recolor(text, main, o.tone2?.value)
}

// The emblems' dark and light variants (render-icon.py MONO): white or black, tone 2 the other.
val MONO = mapOf("dark" to ("#ffffff" to "#000000"), "light" to ("#000000" to "#ffffff"))

// render-icon.py source_text() for an emblem alone: dark or light, white or black (MONO); auto, both in one file,
// following the viewer's mode (autoSvg); kde, the white one in KDE's classes (kdeSvg). The color variant, and any
// other, is the text as it is.
fun emblemVariant(text: String, variant: String): String = when (variant) {
    "auto" -> autoSvg(emblemVariant(text, "dark"), emblemVariant(text, "light"))
    "kde" -> kdeSvg(emblemVariant(text, "dark"))
    "symbolic" -> symbolicSvg(emblemVariant(text, "dark"))
    in MONO -> MONO.getValue(variant).let { recolor(text, it.first, it.second) }
    else -> text
}

private const val LIGHT_MEDIA = "@media (prefers-color-scheme: light)"
// An icon's colors block: id icon-colors, or current-color-scheme in icons published before rootiest-icons moved off the
// id KDE takes over (its make-emblem-icons.py SCHEME_ID).
val SCHEME_ID_RE = Regex("id=\"(?:icon-colors|current-color-scheme)\"")
val SCHEME_BLOCK = Regex("(<style id=\"(?:icon-colors|current-color-scheme)\"[^>]*>)([\\s\\S]*?)(</style>)")

// The generator's kde_svg(): an icon for KDE Plasma from one drawn white on dark (the dark variant, or an emblem
// recolored white). KDE replaces a current-color-scheme block with its palette, so each color becomes a KDE class:
// white and greys ColorScheme-Text (greys at their level as fill- and stroke-opacity, parts inside a dimmed one reset to
// theirs), black and an emblem's second tone (ColorScheme-Emblem2, drawn under the first, which leaves a hole for it:
// a cut-out in one color) ColorScheme-Background. Masks and clip paths keep their colors. The block keeps Breeze's
// colors for anything but KDE, dark and (prefers-color-scheme) light.
private val KDE_COLORS = linkedMapOf("Text" to ("#fcfcfc" to "#232629"), "Background" to ("#2a2e32" to "#eff0f1"))
private val KDE_PAINT = Regex("((?:fill|stroke|stop-color|color)\\s*(?:=\\s*\"|:\\s*))(#[0-9a-fA-F]{3,8})\\b")

private fun kdeLevel(color: String): Int {
    var x = color.removePrefix("#")
    x = if (x.length == 3 || x.length == 4) x.take(3).map { "$it$it" }.joinToString("") else x.take(6)
    return (listOf(0, 2, 4).maxOf { x.substring(it, it + 2).toInt(16) } * 100 + 127) / 255
}

fun kdeSvg(dark: String): String {
    val rules = LinkedHashMap<String, String>()
    SCHEME_BLOCK.find(dark)?.let { m ->
        Regex("\\.(ColorScheme-\\w+)\\{color:(#[0-9a-fA-F]+)\\}").findAll(m.groupValues[2].split("@media")[0])
            .forEach { rules[it.groupValues[1]] = it.groupValues[2] }
    }
    val used = HashSet<String>()
    val out = StringBuilder()
    val stack = ArrayList<Int>().apply { add(100) }
    var skip = 0
    for (tok0 in splitTags(dark)) {
        var tok = tok0
        val tag = Regex("^</?([\\w:-]+)").find(tok)
        if (!tok.startsWith("<") || tok.startsWith("<!") || tok.startsWith("<?") || tag == null) { out.append(tok); continue }
        val name = tag.groupValues[1]
        if (tok.startsWith("</")) {
            if (name == "mask" || name == "clipPath") skip--
            if (stack.size > 1 && name != "style" && name != "svg") stack.removeAt(stack.size - 1)
            out.append(tok)
            continue
        }
        val closed = tok.endsWith("/>")
        if (name == "svg" || name == "style") { out.append(tok); continue }
        if ((name == "mask" || name == "clipPath") && !closed) skip++
        var level: Int? = null
        val inherited = stack.last()
        if (skip == 0) {
            val names = Regex("\\sclass=\"([^\"]*)\"").find(tok)?.groupValues?.get(1)?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: emptyList()
            val colored = names.filter { it in rules }
            val paint = KDE_PAINT.find(tok)
            level = if ("ColorScheme-Emblem2" in names) 0
                else if (colored.isNotEmpty()) kdeLevel(rules.getValue(colored[0])) else paint?.let { kdeLevel(it.groupValues[2]) }
            if (level != null) {
                val kde = if (level < 5) "ColorScheme-Background" else "ColorScheme-Text"
                used += kde.substring(12)
                val kept = names.filter { it !in rules && !it.startsWith("ColorScheme-") }
                tok = KDE_PAINT.replace(tok, "$1currentColor")
                tok = Regex("\\sclass=\"[^\"]*\"").replace(tok, "")
                tok = Regex("\\s(?:fill|stroke)-opacity=\"[^\"]*\"").replace(tok, "")
                var attrs = " class=\"${(kept + kde).joinToString(" ")}\""
                if (kde.endsWith("Background")) level = 100
                if (level != inherited) {
                    val o = fmtG(level / 100.0)
                    attrs += " fill-opacity=\"$o\" stroke-opacity=\"$o\""
                }
                Regex("^<[\\w:-]+").find(tok)?.let { t -> tok = tok.replaceRange(t.range, t.value + attrs) }
            }
        }
        if (!closed) stack.add(level ?: inherited)
        out.append(tok)
    }
    val text = out.toString()
    val order = KDE_COLORS.keys.filter { it in used }
    val css = order.joinToString("") { ".ColorScheme-$it{color:${KDE_COLORS.getValue(it).first}}" } +
        "@media (prefers-color-scheme: light){" + order.joinToString("") { ".ColorScheme-$it{color:${KDE_COLORS.getValue(it).second}}" } + "}"
    SCHEME_BLOCK.find(text)?.let { b ->
        val body = b.groupValues[2]
        return text.substring(0, b.range.first) + "<style id=\"current-color-scheme\" type=\"text/css\">" +
            body.takeWhile { it.isWhitespace() } + css + body.takeLastWhile { it.isWhitespace() } + "</style>" +
            text.substring(b.range.last + 1)
    }
    val style = "<style id=\"current-color-scheme\" type=\"text/css\">$css</style>"
    Regex("<defs\\b[^>]*?(?<!/)>").find(text)?.let { return text.substring(0, it.range.last + 1) + style + text.substring(it.range.last + 1) }
    val svg = Regex("<svg\\b[^>]*>").find(text) ?: return text
    return text.substring(0, svg.range.last + 1) + "<defs>$style</defs>" + text.substring(svg.range.last + 1)
}
// The generator's symbolic_svg(): a GNOME (GTK) symbolic icon from one drawn white on dark, as kdeSvg takes. GTK keeps
// only the shapes and their opacity, fills a shape unless its own class marks a stroke, and has no background color:
// the kde variant without its ColorScheme-Background parts (tone 2 becomes a hole), each ellipse, polygon, polyline and
// line a path, each shape in GTK's classes (filled and stroked: one copy of each). KDE draws it in its theme too.
private const val SYMBOLIC_FILL = "foreground-fill"
private const val SYMBOLIC_STROKE = "stroke foreground-stroke transparent-fill"
private val SHAPE_GEOMETRY = mapOf("ellipse" to listOf("cx", "cy", "rx", "ry"), "polygon" to listOf("points"),
    "polyline" to listOf("points"), "line" to listOf("x1", "y1", "x2", "y2"))

private fun fnum(v: String): Double =
    Regex("^\\s*(-?\\d*\\.?\\d+(?:[eE][-+]?\\d+)?)").find(v)?.groupValues?.get(1)?.toDouble() ?: 0.0

private fun num3(v: Double): String {
    val t = pyFixed(v, 3).trimEnd('0').removeSuffix(".")
    return if (t == "-0" || t.isEmpty()) "0" else t
}

private fun asPath(tok0: String, name: String): String {
    var tok = tok0
    val geo = SHAPE_GEOMETRY.getValue(name)
    val vals = geo.associateWith { k -> Regex("\\s$k=\"([^\"]*)\"").find(tok)?.groupValues?.get(1) ?: "0" }
    val d = when (name) {
        "ellipse" -> {
            val (cx, cy, rx, ry) = listOf("cx", "cy", "rx", "ry").map { fnum(vals.getValue(it)) }
            "M${num3(cx - rx)} ${num3(cy)}A${num3(rx)} ${num3(ry)} 0 1 0 ${num3(cx + rx)} ${num3(cy)}" +
                "A${num3(rx)} ${num3(ry)} 0 1 0 ${num3(cx - rx)} ${num3(cy)}Z"
        }
        "line" -> "M${vals["x1"]} ${vals["y1"]}L${vals["x2"]} ${vals["y2"]}"
        else -> {
            val pts = Regex("-?[\\d.]+(?:e-?\\d+)?").findAll(vals.getValue("points")).map { it.value }.toList()
            val pairs = (0 until pts.size - 1 step 2).map { "${pts[it]} ${pts[it + 1]}" }
            if (pairs.isNotEmpty()) "M" + pairs.joinToString("L") + (if (name == "polygon") "Z" else "") else "M0 0"
        }
    }
    for (k in geo) tok = Regex("\\s$k=\"[^\"]*\"").replace(tok, "")
    return Regex("^<$name\\b").replaceFirst(tok, Regex.escapeReplacement("<path d=\"$d\""))
}

private fun paintOf(tok: String, prop: String): String? {
    Regex("\\sstyle=\"([^\"]*)\"").find(tok)?.let { st ->
        Regex("(?:^|;)\\s*$prop\\s*:\\s*([^;]+)").find(st.groupValues[1])?.let { return it.groupValues[1].trim() }
    }
    return Regex("\\s$prop=\"([^\"]*)\"").find(tok)?.groupValues?.get(1)?.trim()
}

private fun addClass(tok: String, cls: String): String {
    Regex("\\sclass=\"([^\"]*)\"").find(tok)?.let { m ->
        return tok.replaceRange(m.range, " class=\"${(m.groupValues[1] + " " + cls).trim()}\"")
    }
    val t = Regex("^<[\\w:-]+").find(tok) ?: return tok
    return tok.replaceRange(t.range, "${t.value} class=\"$cls\"")
}

private fun setPaint(tok0: String, prop: String, value: String): String {
    var tok = Regex("\\s$prop=\"[^\"]*\"").replace(tok0, "")
    tok = Regex("\\sstyle=\"([^\"]*)\"").replace(tok) { m ->
        " style=\"" + Regex("(?:^|;)\\s*$prop\\s*:[^;]*").replace(m.groupValues[1], "").trim(';') + "\""
    }
    tok = tok.replace(" style=\"\"", "")
    val t = Regex("^<[\\w:-]+").find(tok) ?: return tok
    return tok.replaceRange(t.range, "${t.value} $prop=\"$value\"")
}

fun symbolicSvg(dark: String): String {
    val out = StringBuilder()
    val stack = ArrayList<Pair<String, String>>().apply { add("black" to "none") }
    var drop = 0
    var defs = 0
    for (tok0 in splitTags(kdeSvg(dark))) {
        var tok = tok0
        val tag = if (tok.startsWith("<") && !tok.startsWith("<!") && !tok.startsWith("<?")) Regex("^<(/?)([\\w:-]+)").find(tok) else null
        if (tag == null) { if (drop == 0) out.append(tok); continue }
        var name = tag.groupValues[2]
        val closed = tok.endsWith("/>")
        if (tag.groupValues[1].isNotEmpty()) {
            if (drop > 0) { drop--; continue }
            if (name == "mask" || name == "clipPath") defs--
            if (stack.size > 1 && name != "style") stack.removeAt(stack.size - 1)
            out.append(tok)
            continue
        }
        if (drop > 0) { if (!closed) drop++; continue }
        if ("ColorScheme-Background" in (Regex("\\sclass=\"([^\"]*)\"").find(tok)?.groupValues?.get(1) ?: "")) {
            if (!closed) drop++ // tone 2 and black parts: holes
            continue
        }
        val line = name == "line" // no area: only ever stroked
        if (name in SHAPE_GEOMETRY) { tok = asPath(tok, name); name = "path" }
        var (fill, stroke) = stack.last()
        fill = paintOf(tok, "fill")?.takeIf { it.isNotEmpty() } ?: fill
        stroke = paintOf(tok, "stroke")?.takeIf { it.isNotEmpty() } ?: stroke
        if (name == "style") { out.append(tok); continue }
        if ((name == "mask" || name == "clipPath") && !closed) defs++
        if ((name == "rect" || name == "circle" || name == "path") && defs == 0) {
            val filled = fill != "none" && fill != "transparent" && !line
            val stroked = stroke != "none" && stroke != "transparent"
            if (filled && stroked && closed) {
                out.append(addClass(setPaint(tok, "stroke", "none"), SYMBOLIC_FILL))
                tok = addClass(setPaint(Regex("\\sid=\"[^\"]*\"").replace(tok, ""), "fill", "none"), SYMBOLIC_STROKE)
            } else if (stroked && !filled) tok = addClass(tok, SYMBOLIC_STROKE)
            else if (filled) tok = addClass(tok, SYMBOLIC_FILL)
        }
        if (!closed) stack.add(fill to stroke)
        out.append(tok)
    }
    return Regex("\\.ColorScheme-Background\\{color:#[0-9a-fA-F]+\\}").replace(out.toString(), "")
}
private const val COLOR_PROPS = "fill|stroke|stop-color|flood-color|lighting-color|color"
private val TAG_COLOR = Regex("\\s($COLOR_PROPS)=\"(#[0-9a-fA-F]{3,8}\\b)\"")
private val STYLE_COLOR = Regex("(?:^|;)\\s*($COLOR_PROPS)\\s*:\\s*(#[0-9a-fA-F]{3,8}\\b)")
private val CSS_RULE = Regex("([^{}]+)\\{([^{}]*)\\}")
private val ANY_TAG = Regex("<[^>]*>")
private val DEFS_OPEN = Regex("<defs\\b[^>]*>")

// render-icon.py tag_colors(): {property: hex color} a tag sets, by attribute or in its style attribute (which wins).
private fun tagColors(tag: String): Map<String, String> {
    val found = LinkedHashMap<String, String>()
    for (m in TAG_COLOR.findAll(tag)) found[m.groupValues[1]] = m.groupValues[2]
    for (m in STYLE_COLOR.findAll(getAttr(tag, "style") ?: "")) found[m.groupValues[1]] = m.groupValues[2]
    return found
}

// render-icon.py with_class(): a start tag with cls added to its classes.
private fun withClass(tag: String, cls: String): String {
    if (getAttr(tag, "class") != null) {
        val m = Regex("(\\sclass=)([\"'])(.*?)\\2").find(tag) ?: return tag
        return tag.replaceRange(m.range, "${m.groupValues[1]}${m.groupValues[2]}${m.groupValues[3]} $cls${m.groupValues[2]}")
    }
    val m = Regex("^<[\\w:-]+").find(tag) ?: return tag
    return tag.replaceRange(m.range, "${m.value} class=\"$cls\"")
}

// render-icon.py without_colors(): a start tag without these color properties, as attributes or in its style
// attribute (an emptied one goes).
private fun withoutColors(tag0: String, props: List<String>): String {
    var tag = tag0
    for (k in props) tag = Regex("\\s$k=\"#[0-9a-fA-F]{3,8}\\b\"").replace(tag, "")
    val style = getAttr(tag, "style") ?: return tag
    val drop = Regex("\\s*(${props.joinToString("|")})\\s*:\\s*#[0-9a-fA-F]{3,8}\\b\\s*")
    val kept = style.split(";").filter { it.isNotBlank() && !drop.matches(it) }.joinToString(";")
    val m = Regex("\\sstyle=([\"']).*?\\1").find(tag) ?: return tag
    return tag.replaceRange(m.range, if (kept.isNotEmpty()) " style=\"$kept\"" else "")
}

// Python's re.split(r"(<[^>]*>)", text): the text between tags and the tags, alternately, text first and last.
private fun splitTags(text: String): MutableList<String> {
    val out = ArrayList<String>()
    var at = 0
    for (m in ANY_TAG.findAll(text)) {
        out += text.substring(at, m.range.first)
        out += m.value
        at = m.range.last + 1
    }
    out += text.substring(at)
    return out
}

// render-icon.py auto_svg(): one SVG that is `dark` in dark mode and `light` in light mode, two versions of one drawing
// that differ only in colors (an emblem's dark and light variants): dark's text, with a prefers-color-scheme: light
// block holding light's colors where they differ, as the published auto/ files have them. A stylesheet rule's color
// goes there under the rule's selector; an element's own (an attribute, or its style attribute, as in an emblem drawn
// in hex colors) moves to the stylesheet: the element gets a class, auto-N, ruled with its dark colors and, in the
// light block, its light ones, so no rule has to win over a style attribute (AndroidSVG lets none).
fun autoSvg(dark: String, light: String): String {
    fun differ(): Nothing = throw UnusableSvg("the dark and light versions differ in more than their colors")
    val ds = splitTags(dark)
    val ls = splitTags(light)
    if (ds.size != ls.size) differ()
    val out = ArrayList(ds)
    val lightRules = LinkedHashMap<Int, MutableList<String>>()
    val classes = LinkedHashMap<Pair<String, String>, String>()
    var scheme: Int? = null
    for (i in ds.indices) {
        val d = ds[i]
        val l = ls[i]
        val inStyle = i > 0 && ds[i - 1].startsWith("<style")
        if (inStyle && SCHEME_ID_RE.containsMatchIn(ds[i - 1])) scheme = i
        if (d == l) continue
        if (HEX_RE.replace(d, "#") != HEX_RE.replace(l, "#") || (inStyle && "prefers-color-scheme" in d)) differ()
        if (d.startsWith("<")) {
            val dc = tagColors(d)
            val lc = tagColors(l)
            val diff = lc.filter { (k, v) -> dc[k] != v }.keys.toList()
            if (diff.any { it !in dc }) differ()
            val key = diff.joinToString(";") { "$it:${dc.getValue(it)}" } to diff.joinToString(";") { "$it:${lc.getValue(it)}" }
            out[i] = withClass(withoutColors(d, diff), classes.getOrPut(key) { "auto-${classes.size + 1}" })
        } else if (inStyle) {
            lightRules[i] = CSS_RULE.findAll(d).zip(CSS_RULE.findAll(l))
                .filter { (a, b) -> a.groupValues[2] != b.groupValues[2] }
                .map { (_, b) -> "${b.groupValues[1].trim()}{${b.groupValues[2]}}" }.toMutableList()
        } else {
            differ()
        }
    }
    val base = classes.entries.joinToString("") { (k, cls) -> ".$cls{${k.first}}" }
    val tagged = classes.map { (k, cls) -> ".$cls{${k.second}}" }
    if (tagged.isNotEmpty() && scheme == null) {
        // no stylesheet for the colors yet: one, in the defs (made if there are none)
        val style = "<style id=\"icon-colors\" type=\"text/css\">$base$LIGHT_MEDIA{${tagged.joinToString("")}}</style>"
        val at = out.indexOfFirst { DEFS_OPEN.matches(it) && !it.endsWith("/>") }
        if (at < 0) {
            val svg = out.indexOfFirst { it.startsWith("<svg") }
            if (svg < 0) differ()
            out[svg] += "<defs>$style</defs>"
        } else {
            out[at] += style
        }
    } else if (tagged.isNotEmpty()) {
        lightRules.getOrPut(scheme!!) { ArrayList() }.addAll(tagged)
    }
    for ((i, rules) in lightRules) {
        if (rules.isEmpty()) continue
        val core = out[i].trimEnd()
        out[i] = "$core${if (i == scheme) base else ""}$LIGHT_MEDIA{${rules.joinToString("")}}${out[i].substring(core.length)}"
    }
    return out.joinToString("")
}
