package com.example.aioffline

// Sinh bởi tools/mau-ve/gen_mau.py (A05.45). Đừng sửa tay: sửa tệp đó rồi chạy lại.

internal object MauVeData {
    /** Họ màu: sáng, chính, tối, rất tối. */
    val FAMILIES: Map<String, List<String>> = mapOf(
        "do" to listOf("#fca5a5", "#ef4444", "#b91c1c", "#7f1d1d"),
        "cam" to listOf("#fdba74", "#f97316", "#c2410c", "#78350f"),
        "vang" to listOf("#fef08a", "#facc15", "#f97316", "#c2410c"),
        "xanh_la" to listOf("#86efac", "#22c55e", "#15803d", "#14532d"),
        "xanh_troi" to listOf("#a5f3fc", "#38bdf8", "#1d4ed8", "#1e3a8a"),
        "xanh_duong" to listOf("#38bdf8", "#1d4ed8", "#1e3a8a", "#0b1220"),
        "tim" to listOf("#f9a8d4", "#8b5cf6", "#1e3a8a", "#0b1220"),
        "hong" to listOf("#ffffff", "#f9a8d4", "#f472b6", "#b91c1c"),
        "nau" to listOf("#d6a77a", "#a16207", "#78350f", "#78350f"),
        "nau_nhat" to listOf("#fde68a", "#d6a77a", "#a16207", "#78350f"),
        "xam" to listOf("#e5e7eb", "#94a3b8", "#475569", "#1f2937"),
        "den" to listOf("#475569", "#1f2937", "#0b1220", "#1f2937"),
        "trang" to listOf("#ffffff", "#ffffff", "#e5e7eb", "#94a3b8"),
        "kem" to listOf("#ffffff", "#fde68a", "#d6a77a", "#a16207"),
        "bac" to listOf("#ffffff", "#e5e7eb", "#94a3b8", "#475569"),
    )
    val COLOR_WORDS: List<Pair<String, String>> = listOf(
        "xanh lá cây" to "xanh_la",
        "xanh lá" to "xanh_la",
        "xanh lục" to "xanh_la",
        "xanh dương" to "xanh_duong",
        "xanh lam" to "xanh_duong",
        "xanh nước biển" to "xanh_duong",
        "xanh da trời" to "xanh_troi",
        "xanh biển" to "xanh_duong",
        "xanh nhạt" to "xanh_troi",
        "nâu nhạt" to "nau_nhat",
        "vàng nâu" to "nau_nhat",
        "vàng kim" to "vang",
        "vàng óng" to "vang",
        "màu da" to "kem",
        "màu kem" to "kem",
        "màu bạc" to "bac",
        "màu ghi" to "xam",
        "đen tuyền" to "den",
        "trắng tinh" to "trang",
        "đỏ" to "do",
        "cam" to "cam",
        "vàng" to "vang",
        "xanh" to "xanh_troi",
        "tím" to "tim",
        "hồng" to "hong",
        "nâu" to "nau",
        "xám" to "xam",
        "đen" to "den",
        "trắng" to "trang",
        "red" to "do",
        "orange" to "cam",
        "yellow" to "vang",
        "green" to "xanh_la",
        "blue" to "xanh_troi",
        "purple" to "tim",
        "pink" to "hong",
        "brown" to "nau",
        "gray" to "xam",
        "grey" to "xam",
        "black" to "den",
        "white" to "trang",
        "gold" to "vang",
        "golden" to "vang",
        "silver" to "bac",
    )
    val DARK: Set<String> = setOf("den", "xanh_duong")

    val ALL: List<MauVe.Mau> = listOf(
        MauVe.Mau(
            "cho", "chú chó ngồi", listOf("chó", "cún", "cẩu", "puppy", "dog", "doggy"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M67 84 C80 82 85 72 83 63 C82 58.5 87 57.5 88.5 62 C91.5 73 85 87 70 89 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- tai trái (cụp) -->
<path d="M37 17 C26 12 15 18 12 31 C9 44 12 55 19 57.5 C25.5 59.5 28.5 52 28.5 44 C28.5 34 32 26 39 21.5 Z" fill="{C}" stroke="#0b1220" stroke-width="3.5"/>
<!-- tai phải (cụp) -->
<path d="M63 17 C74 12 85 18 88 31 C91 44 88 55 81 57.5 C74.5 59.5 71.5 52 71.5 44 C71.5 34 68 26 61 21.5 Z" fill="{C}" stroke="#0b1220" stroke-width="3.5"/>
<!-- mõm -->
<ellipse cx="50" cy="55.5" rx="10.5" ry="7.5" fill="{B}"/>
<!-- mũi -->
<path d="M45.8 50.2 Q50 48 54.2 50.2 Q53 54.4 50 54.9 Q47 54.4 45.8 50.2 Z" fill="#0b1220"/>
<ellipse cx="48.4" cy="50.3" rx="1.5" ry="0.8" fill="#ffffff"/>
<!-- miệng -->
<path d="M50 54.9 L50 57.2 M45 56.8 Q47.5 60.2 50 57.2 Q52.5 60.2 55 56.8" fill="none" stroke="#0b1220" stroke-width="1.8"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#d6a77a", 'S' to "#a16207", 'H' to "#fde68a", 'C' to "#78350f", 'B' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#fdba74", 'S' to "#f97316", 'H' to "#fdba74", 'C' to "#c2410c", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- vòng cổ -->
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#ef4444" stroke-width="3.6"/>
<circle cx="50" cy="71.2" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>"""),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'C' to "#a16207", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- vòng cổ -->
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#1d4ed8" stroke-width="3.6"/>
<circle cx="50" cy="71.2" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>"""),
                MauVe.Look(mapOf('A' to "#1f2937", 'S' to "#0b1220", 'H' to "#475569", 'C' to "#1f2937", 'B' to "#d6a77a", 'D' to "#f9a8d4", 'K' to "#ffffff"), """<!-- vòng cổ -->
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#ef4444" stroke-width="3.6"/>
<circle cx="50" cy="71.2" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0, 'C' to 3)
        ),
        MauVe.Mau(
            "meo", "chú mèo ngồi", listOf("mèo", "miu", "mướp", "kitty", "kitten", "cat"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M66 87 C84 90 90 76 85 65 C82 58 86 53 91 57" fill="none" stroke="#0b1220" stroke-width="11.5"/>
<path d="M66 87 C84 90 90 76 85 65 C82 58 86 53 91 57" fill="none" stroke="{A}" stroke-width="5.5"/>
<!-- tai trái -->
<path d="M20 34 L22.5 10 Q23.5 4.5 28.5 7.5 L47 20 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M25 28 L26.3 13.5 L39.5 21.5 Z" fill="{D}"/>
<!-- tai phải -->
<path d="M80 34 L77.5 10 Q76.5 4.5 71.5 7.5 L53 20 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M75 28 L73.7 13.5 L60.5 21.5 Z" fill="{D}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- mõm -->
<ellipse cx="46.6" cy="55.6" rx="4.6" ry="3.6" fill="{B}"/>
<ellipse cx="53.4" cy="55.6" rx="4.6" ry="3.6" fill="{B}"/>
<!-- mũi -->
<path d="M47.4 51.6 L52.6 51.6 L50 54.4 Z" fill="#f472b6" stroke="#0b1220" stroke-width="1.2"/>
<!-- miệng -->
<path d="M50 54.4 L50 55.8 M46.2 55.6 Q48.2 58.4 50 55.8 Q51.8 58.4 53.8 55.6" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<!-- ria -->
<line x1="31" y1="53" x2="14" y2="50" stroke="#0b1220" stroke-width="1.6"/>
<line x1="69" y1="53" x2="86" y2="50" stroke="#0b1220" stroke-width="1.6"/>
<line x1="31" y1="56.5" x2="14" y2="58" stroke="#0b1220" stroke-width="1.6"/>
<line x1="69" y1="56.5" x2="86" y2="58" stroke="#0b1220" stroke-width="1.6"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#fdba74", 'S' to "#f97316", 'H' to "#fef08a", 'B' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#94a3b8", 'S' to "#475569", 'H' to "#e5e7eb", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="30,17 20,11 21,24" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>
<polygon points="30,17 40,11 39,24" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>
<circle cx="30" cy="17" r="3" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>"""),
                MauVe.Look(mapOf('A' to "#1f2937", 'S' to "#0b1220", 'H' to "#475569", 'B' to "#475569", 'D' to "#f9a8d4", 'K' to "#facc15"), """<!-- vòng cổ -->
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#ef4444" stroke-width="3.6"/>
<circle cx="50" cy="71.2" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>"""),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- vòng cổ -->
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#38bdf8" stroke-width="3.6"/>
<circle cx="50" cy="71.2" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "tho", "chú thỏ ngồi", listOf("thỏ", "bunny", "rabbit"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<circle cx="70" cy="90" r="6" fill="{B}" stroke="#0b1220" stroke-width="3"/>
<!-- tai trái (dài) -->
<ellipse cx="38" cy="22" rx="7.5" ry="19" transform="rotate(-10 38 22)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="38.3" cy="23" rx="3.6" ry="13.5" transform="rotate(-10 38.3 23)" fill="{D}"/>
<!-- tai phải (dài) -->
<ellipse cx="62" cy="22" rx="7.5" ry="19" transform="rotate(10 62 22)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="61.7" cy="23" rx="3.6" ry="13.5" transform="rotate(10 61.7 23)" fill="{D}"/>
<!-- thân -->
<ellipse cx="50" cy="82" rx="20" ry="14" fill="{A}"/>
<ellipse cx="50" cy="85" rx="10" ry="8.4" fill="{B}"/>
<path d="M69.3 78.4 A20 14 0 0 1 46.5 95.8 A24.4 17.1 0 0 0 69.3 78.4 Z" fill="{S}"/>
<ellipse cx="50" cy="82" rx="20" ry="14" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="94" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="95.5" x2="38.5" y2="98" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="95.5" x2="42.5" y2="98" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="94" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="95.5" x2="57.5" y2="98" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="95.5" x2="61.5" y2="98" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="50" rx="29" ry="24" fill="{A}"/>
<path d="M78.7 46.7 A29 24 0 0 1 41 72.8 A34.8 28.8 0 0 0 78.7 46.7 Z" fill="{S}"/>
<ellipse cx="34.9" cy="35.6" rx="6" ry="3.4" transform="rotate(-30 34.9 35.6)" fill="{H}"/>
<ellipse cx="50" cy="50" rx="29" ry="24" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- mũi -->
<path d="M47.8 60.2 L52.2 60.2 L50 62.6 Z" fill="#f472b6" stroke="#0b1220" stroke-width="1.2"/>
<!-- miệng -->
<path d="M50 62.6 L50 64 M46.6 63.8 Q48.4 66.4 50 64 Q51.6 66.4 53.4 63.8" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<!-- răng -->
<rect x="48.2" y="64.6" width="3.6" height="3.2" fill="#ffffff" stroke="#0b1220" stroke-width="1.1"/>
<!-- má hồng -->
<ellipse cx="31" cy="61" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="69" cy="61" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="39" cy="53" rx="6.3" ry="7.6" fill="{K}"/>
<ellipse cx="39" cy="53" rx="4.5" ry="5.8" fill="#0b1220"/>
<circle cx="37.3" cy="50.4" r="2" fill="#ffffff"/>
<circle cx="40.5" cy="55.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61" cy="53" rx="6.3" ry="7.6" fill="{K}"/>
<ellipse cx="61" cy="53" rx="4.5" ry="5.8" fill="#0b1220"/>
<circle cx="59.3" cy="50.4" r="2" fill="#ffffff"/>
<circle cx="62.5" cy="55.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#d6a77a", 'S' to "#a16207", 'H' to "#fde68a", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="62,30 52,24 53,37" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>
<polygon points="62,30 72,24 71,37" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>
<circle cx="62" cy="30" r="3" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>"""),
                MauVe.Look(mapOf('A' to "#94a3b8", 'S' to "#475569", 'H' to "#e5e7eb", 'B' to "#ffffff", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "gau", "chú gấu ngồi", listOf("gấu", "gấu bông", "teddy", "bear"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- tai trái -->
<circle cx="26" cy="19" r="10" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="27" cy="20" r="5.5" fill="{B}"/>
<!-- tai phải -->
<circle cx="74" cy="19" r="10" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="73" cy="20" r="5.5" fill="{B}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- mõm -->
<ellipse cx="50" cy="55" rx="10" ry="7.5" fill="{B}"/>
<!-- mũi -->
<ellipse cx="50" cy="51.5" rx="4.2" ry="3" fill="#0b1220"/>
<ellipse cx="48.6" cy="50.6" rx="1.3" ry="0.7" fill="#ffffff"/>
<!-- miệng -->
<path d="M50 54.5 L50 57 M46 56.5 Q50 60.5 54 56.5" fill="none" stroke="#0b1220" stroke-width="1.8"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#a16207", 'S' to "#78350f", 'H' to "#d6a77a", 'B' to "#d6a77a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#d6a77a", 'S' to "#a16207", 'H' to "#fde68a", 'B' to "#fde68a", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="50,69.5 42,64.7 42.8,75.1" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<polygon points="50,69.5 58,64.7 57.2,75.1" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="50" cy="69.5" r="2.4" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>"""),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- vòng cổ -->
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#38bdf8" stroke-width="3.6"/>
<circle cx="50" cy="71.2" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "gau_truc", "chú gấu trúc ngồi", listOf("gấu trúc", "panda"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- tai trái -->
<circle cx="26" cy="19" r="10" fill="{C}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="27" cy="20" r="5.5" fill="{C}"/>
<!-- tai phải -->
<circle cx="74" cy="19" r="10" fill="{C}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="73" cy="20" r="5.5" fill="{C}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- tay -->
<ellipse cx="31" cy="73" rx="6.5" ry="11" transform="rotate(18 31 73)" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="69" cy="73" rx="6.5" ry="11" transform="rotate(-18 69 73)" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- vằn, đốm -->
<!-- quầng mắt -->
<ellipse cx="37.5" cy="45" rx="9.5" ry="12" transform="rotate(28 37.5 45)" fill="{C}"/>
<ellipse cx="62.5" cy="45" rx="9.5" ry="12" transform="rotate(-28 62.5 45)" fill="{C}"/>
<!-- mõm -->
<ellipse cx="50" cy="55" rx="10" ry="7.5" fill="{B}"/>
<!-- mũi -->
<ellipse cx="50" cy="51.5" rx="4.2" ry="3" fill="#0b1220"/>
<ellipse cx="48.6" cy="50.6" rx="1.3" ry="0.7" fill="#ffffff"/>
<!-- miệng -->
<path d="M50 54.5 L50 57 M46 56.5 Q50 60.5 54 56.5" fill="none" stroke="#0b1220" stroke-width="1.8"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#ffffff", 'C' to "#1f2937", 'D' to "#f9a8d4", 'K' to "#ffffff")),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#ffffff", 'C' to "#1f2937", 'D' to "#f9a8d4", 'K' to "#ffffff"), """<!-- nơ -->
<polygon points="31,17 21,11 22,24" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<polygon points="31,17 41,11 40,24" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="31" cy="17" r="3" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "heo", "chú heo con", listOf("heo", "lợn", "heo con", "lợn con", "pig", "piggy"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M70 80 C77 79 81 73 77 70.5 C73.5 68.5 72.5 75 77.5 76" fill="none" stroke="#0b1220" stroke-width="7"/>
<path d="M70 80 C77 79 81 73 77 70.5 C73.5 68.5 72.5 75 77.5 76" fill="none" stroke="{A}" stroke-width="3"/>
<!-- tai trái -->
<path d="M23 30 L20 9.5 Q21 6 24.5 8 L41 19.5 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M25 25 L23.5 13 L34 19.5 Z" fill="{C}"/>
<!-- tai phải -->
<path d="M77 30 L80 9.5 Q79 6 75.5 8 L59 19.5 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M75 25 L76.5 13 L66 19.5 Z" fill="{C}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- mũi heo -->
<ellipse cx="50" cy="54.5" rx="9" ry="6.5" fill="{C}" stroke="#0b1220" stroke-width="2.2"/>
<ellipse cx="46.8" cy="54.5" rx="1.6" ry="2.5" fill="#7f1d1d"/>
<ellipse cx="53.2" cy="54.5" rx="1.6" ry="2.5" fill="#7f1d1d"/>
<!-- miệng -->
<path d="M45.5 62.5 Q50 65 54.5 62.5" fill="none" stroke="#0b1220" stroke-width="1.8"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'B' to "#ffffff", 'C' to "#f472b6", 'D' to "#f472b6")),
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'B' to "#ffffff", 'C' to "#f472b6", 'D' to "#f472b6"), """<!-- nơ -->
<polygon points="30,18 20,12 21,25" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>
<polygon points="30,18 40,12 39,25" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>
<circle cx="30" cy="18" r="3" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>"""),
                MauVe.Look(mapOf('A' to "#fde68a", 'S' to "#d6a77a", 'H' to "#ffffff", 'B' to "#ffffff", 'C' to "#d6a77a", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "cao", "chú cáo ngồi", listOf("cáo", "fox"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M64 86 C82 94 99 80 96 61 C94.5 51 87 46 81 50 C86 58 84 72 68 76 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M96 61 C94.5 51 87 46 81 50 C84 54 85.5 58 86 62 C89.5 63.5 93 63 96 61 Z" fill="{B}"/>
<path d="M64 86 C82 94 99 80 96 61 C94.5 51 87 46 81 50 C86 58 84 72 68 76 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- tai trái -->
<path d="M20 34 L22.5 10 Q23.5 4.5 28.5 7.5 L47 20 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M25 28 L26.3 13.5 L39.5 21.5 Z" fill="{C}"/>
<!-- tai phải -->
<path d="M80 34 L77.5 10 Q76.5 4.5 71.5 7.5 L53 20 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M75 28 L73.7 13.5 L60.5 21.5 Z" fill="{C}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- má trắng -->
<path d="M21 45 Q35 43 50 56 Q65 43 79 45 Q77 61 63 65.5 Q50 68.5 37 65.5 Q23 61 21 45 Z" fill="{B}"/>
<!-- mũi -->
<ellipse cx="50" cy="56.5" rx="3.4" ry="2.4" fill="#0b1220"/>
<!-- miệng -->
<path d="M50 58.5 L50 60 M46.5 59.8 Q48.3 62 50 60 Q51.7 62 53.5 59.8" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'B' to "#ffffff", 'D' to "#f9a8d4", 'C' to "#1f2937")),
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'B' to "#ffffff", 'D' to "#f9a8d4", 'C' to "#1f2937"), """<!-- vòng cổ -->
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#38bdf8" stroke-width="3.6"/>
<circle cx="50" cy="71.2" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>"""),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#ffffff", 'D' to "#f9a8d4", 'C' to "#94a3b8"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "soi", "chú sói ngồi", listOf("sói", "chó sói", "wolf"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M64 86 C82 94 99 80 96 61 C94.5 51 87 46 81 50 C86 58 84 72 68 76 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M96 61 C94.5 51 87 46 81 50 C84 54 85.5 58 86 62 C89.5 63.5 93 63 96 61 Z" fill="{B}"/>
<path d="M64 86 C82 94 99 80 96 61 C94.5 51 87 46 81 50 C86 58 84 72 68 76 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- tai trái -->
<path d="M20 34 L22.5 10 Q23.5 4.5 28.5 7.5 L47 20 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M25 28 L26.3 13.5 L39.5 21.5 Z" fill="{C}"/>
<!-- tai phải -->
<path d="M80 34 L77.5 10 Q76.5 4.5 71.5 7.5 L53 20 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M75 28 L73.7 13.5 L60.5 21.5 Z" fill="{C}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- má trắng -->
<path d="M21 45 Q35 43 50 56 Q65 43 79 45 Q77 61 63 65.5 Q50 68.5 37 65.5 Q23 61 21 45 Z" fill="{B}"/>
<!-- mũi -->
<ellipse cx="50" cy="56.5" rx="3.4" ry="2.4" fill="#0b1220"/>
<!-- miệng -->
<path d="M50 58.5 L50 60 M46.5 59.8 Q48.3 62 50 60 Q51.7 62 53.5 59.8" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#94a3b8", 'S' to "#475569", 'H' to "#e5e7eb", 'B' to "#ffffff", 'D' to "#f9a8d4", 'C' to "#475569")),
                MauVe.Look(mapOf('A' to "#1f2937", 'S' to "#0b1220", 'H' to "#475569", 'B' to "#94a3b8", 'D' to "#f9a8d4", 'C' to "#0b1220", 'K' to "#facc15"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "ho", "chú hổ con", listOf("hổ", "cọp", "tiger"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M66 87 C84 90 90 76 85 65 C82 58 86 53 91 57" fill="none" stroke="#0b1220" stroke-width="11.5"/>
<path d="M66 87 C84 90 90 76 85 65 C82 58 86 53 91 57" fill="none" stroke="{A}" stroke-width="5.5"/>
<line x1="81.5" y1="86" x2="84.5" y2="82" stroke="{C}" stroke-width="3"/>
<line x1="86.5" y1="77" x2="89.5" y2="75.5" stroke="{C}" stroke-width="3"/>
<line x1="84" y1="66.5" x2="87.5" y2="65" stroke="{C}" stroke-width="3"/>
<!-- tai trái -->
<circle cx="27" cy="20" r="9" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="28" cy="21" r="5" fill="{B}"/>
<!-- tai phải -->
<circle cx="73" cy="20" r="9" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="72" cy="21" r="5" fill="{B}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- vằn, đốm -->
<path d="M50 15.5 L50 23" fill="none" stroke="{C}" stroke-width="3"/>
<path d="M42.5 17 Q45 21 44 25" fill="none" stroke="{C}" stroke-width="2.6"/>
<path d="M57.5 17 Q55 21 56 25" fill="none" stroke="{C}" stroke-width="2.6"/>
<path d="M20.5 37 Q26 38.5 30 36.5" fill="none" stroke="{C}" stroke-width="2.6"/>
<path d="M21 44 Q25.5 44.5 28.5 43" fill="none" stroke="{C}" stroke-width="2.4"/>
<path d="M79.5 37 Q74 38.5 70 36.5" fill="none" stroke="{C}" stroke-width="2.6"/>
<path d="M79 44 Q74.5 44.5 71.5 43" fill="none" stroke="{C}" stroke-width="2.4"/>
<path d="M29.5 70 Q34 71 35 75" fill="none" stroke="{C}" stroke-width="2.6"/>
<path d="M70.5 70 Q66 71 65 75" fill="none" stroke="{C}" stroke-width="2.6"/>
<path d="M29 79 Q33 79.5 34 83" fill="none" stroke="{C}" stroke-width="2.4"/>
<path d="M71 79 Q67 79.5 66 83" fill="none" stroke="{C}" stroke-width="2.4"/>
<!-- mõm -->
<ellipse cx="46.6" cy="55.6" rx="4.6" ry="3.6" fill="{B}"/>
<ellipse cx="53.4" cy="55.6" rx="4.6" ry="3.6" fill="{B}"/>
<!-- mũi -->
<path d="M47.4 51.6 L52.6 51.6 L50 54.4 Z" fill="#f472b6" stroke="#0b1220" stroke-width="1.2"/>
<!-- miệng -->
<path d="M50 54.4 L50 55.8 M46.2 55.6 Q48.2 58.4 50 55.8 Q51.8 58.4 53.8 55.6" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<!-- ria -->
<line x1="31" y1="53" x2="14" y2="50" stroke="#0b1220" stroke-width="1.6"/>
<line x1="69" y1="53" x2="86" y2="50" stroke="#0b1220" stroke-width="1.6"/>
<line x1="31" y1="56.5" x2="14" y2="58" stroke="#0b1220" stroke-width="1.6"/>
<line x1="69" y1="56.5" x2="86" y2="58" stroke="#0b1220" stroke-width="1.6"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'B' to "#ffffff", 'D' to "#f9a8d4", 'C' to "#1f2937")),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#94a3b8", 'H' to "#ffffff", 'B' to "#ffffff", 'D' to "#f9a8d4", 'C' to "#1f2937"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "su_tu", "chú sư tử con", listOf("sư tử", "lion"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M67 88 C80 90 86 84 87 74" fill="none" stroke="#0b1220" stroke-width="7.8"/>
<path d="M67 88 C80 90 86 84 87 74" fill="none" stroke="{A}" stroke-width="3.4"/>
<ellipse cx="87.5" cy="71" rx="4.2" ry="5.6" fill="{C}" stroke="#0b1220" stroke-width="2.5"/>
<!-- bờm -->
<circle cx="83" cy="41" r="11.2" fill="#0b1220"/>
<circle cx="78.6" cy="56.5" r="11.2" fill="#0b1220"/>
<circle cx="66.5" cy="67.8" r="11.2" fill="#0b1220"/>
<circle cx="50" cy="72" r="11.2" fill="#0b1220"/>
<circle cx="33.5" cy="67.8" r="11.2" fill="#0b1220"/>
<circle cx="21.4" cy="56.5" r="11.2" fill="#0b1220"/>
<circle cx="17" cy="41" r="11.2" fill="#0b1220"/>
<circle cx="21.4" cy="25.5" r="11.2" fill="#0b1220"/>
<circle cx="33.5" cy="14.2" r="11.2" fill="#0b1220"/>
<circle cx="50" cy="10" r="11.2" fill="#0b1220"/>
<circle cx="66.5" cy="14.2" r="11.2" fill="#0b1220"/>
<circle cx="78.6" cy="25.5" r="11.2" fill="#0b1220"/>
<circle cx="83" cy="41" r="9.5" fill="{C}"/>
<circle cx="78.6" cy="56.5" r="9.5" fill="{C}"/>
<circle cx="66.5" cy="67.8" r="9.5" fill="{C}"/>
<circle cx="50" cy="72" r="9.5" fill="{C}"/>
<circle cx="33.5" cy="67.8" r="9.5" fill="{C}"/>
<circle cx="21.4" cy="56.5" r="9.5" fill="{C}"/>
<circle cx="17" cy="41" r="9.5" fill="{C}"/>
<circle cx="21.4" cy="25.5" r="9.5" fill="{C}"/>
<circle cx="33.5" cy="14.2" r="9.5" fill="{C}"/>
<circle cx="50" cy="10" r="9.5" fill="{C}"/>
<circle cx="66.5" cy="14.2" r="9.5" fill="{C}"/>
<circle cx="78.6" cy="25.5" r="9.5" fill="{C}"/>
<!-- tai trái -->
<circle cx="28" cy="19" r="8" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="29" cy="20" r="4.4" fill="{C}"/>
<!-- tai phải -->
<circle cx="72" cy="19" r="8" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="71" cy="20" r="4.4" fill="{C}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- mõm -->
<ellipse cx="50" cy="55" rx="10" ry="7.5" fill="{B}"/>
<!-- mũi -->
<ellipse cx="50" cy="51.5" rx="4.2" ry="3" fill="#0b1220"/>
<ellipse cx="48.6" cy="50.6" rx="1.3" ry="0.7" fill="#ffffff"/>
<!-- miệng -->
<path d="M50 54.5 L50 57 M46 56.5 Q50 60.5 54 56.5" fill="none" stroke="#0b1220" stroke-width="1.8"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'B' to "#fef08a", 'C' to "#c2410c", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#d6a77a", 'S' to "#a16207", 'H' to "#fde68a", 'B' to "#fde68a", 'C' to "#78350f", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "khi", "chú khỉ con", listOf("khỉ", "monkey"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M66 88 C86 92 92 76 84 70 C78 66 74 73 79 76" fill="none" stroke="#0b1220" stroke-width="9"/>
<path d="M66 88 C86 92 92 76 84 70 C78 66 74 73 79 76" fill="none" stroke="{A}" stroke-width="4"/>
<!-- tai trái -->
<circle cx="20" cy="43" r="8.5" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="21" cy="43" r="4.4" fill="{B}"/>
<!-- tai phải -->
<circle cx="80" cy="43" r="8.5" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="79" cy="43" r="4.4" fill="{B}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- mặt -->
<path d="M50 33 C41 24 25 30 26.5 44 C27.5 52 31 57 36 59 C42 66.5 58 66.5 64 59 C69 57 72.5 52 73.5 44 C75 30 59 24 50 33 Z" fill="{B}"/>
<!-- mũi -->
<ellipse cx="47.6" cy="53" rx="1.2" ry="1.6" fill="#0b1220"/>
<ellipse cx="52.4" cy="53" rx="1.2" ry="1.6" fill="#0b1220"/>
<!-- miệng -->
<path d="M42 57 Q50 63.5 58 57" fill="none" stroke="#0b1220" stroke-width="1.9"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#a16207", 'S' to "#78350f", 'H' to "#d6a77a", 'B' to "#fde68a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#a16207", 'S' to "#78350f", 'H' to "#d6a77a", 'B' to "#fde68a", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="50,14 40,8 41,21" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<polygon points="50,14 60,8 59,21" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="50" cy="14" r="3" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "chuot", "chú chuột nhỏ", listOf("chuột", "mouse", "rat"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M68 88 C84 93 93 84 88 74 C85.5 68 90 63.5 94.5 66" fill="none" stroke="#0b1220" stroke-width="6.2"/>
<path d="M68 88 C84 93 93 84 88 74 C85.5 68 90 63.5 94.5 66" fill="none" stroke="{D}" stroke-width="2.6"/>
<!-- tai trái -->
<circle cx="24" cy="18" r="13" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="25" cy="19" r="7.2" fill="{D}"/>
<!-- tai phải -->
<circle cx="76" cy="18" r="13" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="75" cy="19" r="7.2" fill="{D}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- mũi -->
<circle cx="50" cy="52.5" r="2.6" fill="#f472b6" stroke="#0b1220" stroke-width="1.2"/>
<!-- miệng -->
<path d="M50 55 L50 56.2 M46.4 56 Q48.3 58.6 50 56.2 Q51.7 58.6 53.6 56" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<!-- răng -->
<rect x="48.3" y="57.4" width="3.4" height="3" fill="#ffffff" stroke="#0b1220" stroke-width="1.1"/>
<!-- ria -->
<line x1="31" y1="53" x2="15" y2="50" stroke="#0b1220" stroke-width="1.5"/>
<line x1="31" y1="56.5" x2="15" y2="58" stroke="#0b1220" stroke-width="1.5"/>
<line x1="69" y1="53" x2="85" y2="50" stroke="#0b1220" stroke-width="1.5"/>
<line x1="69" y1="56.5" x2="85" y2="58" stroke="#0b1220" stroke-width="1.5"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="46.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="44" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="44" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="41.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="46.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#94a3b8", 'S' to "#475569", 'H' to "#e5e7eb", 'B' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="50,14 40,8 41,21" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<polygon points="50,14 60,8 59,21" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="50" cy="14" r="3" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>"""),
                MauVe.Look(mapOf('A' to "#d6a77a", 'S' to "#a16207", 'H' to "#fde68a", 'B' to "#ffffff", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "bo", "chú bò sữa", listOf("bò", "bò sữa", "con bê", "cow"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M68 86 C80 88 85 82 86 72" fill="none" stroke="#0b1220" stroke-width="7"/>
<path d="M68 86 C80 88 85 82 86 72" fill="none" stroke="{A}" stroke-width="3"/>
<ellipse cx="86.5" cy="69.5" rx="3.6" ry="5" fill="{C}" stroke="#0b1220" stroke-width="2.4"/>
<!-- sừng -->
<path d="M33 19 Q28 9 34 5 Q35 12 39.5 16 Z" fill="#fde68a" stroke="#0b1220" stroke-width="2.5"/>
<path d="M67 19 Q72 9 66 5 Q65 12 60.5 16 Z" fill="#fde68a" stroke="#0b1220" stroke-width="2.5"/>
<!-- tai -->
<ellipse cx="17" cy="33" rx="9" ry="4.8" transform="rotate(25 17 33)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="17.5" cy="33" rx="5" ry="2.4" transform="rotate(25 17.5 33)" fill="{D}"/>
<ellipse cx="83" cy="33" rx="9" ry="4.8" transform="rotate(-25 83 33)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="82.5" cy="33" rx="5" ry="2.4" transform="rotate(-25 82.5 33)" fill="{D}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- vằn, đốm -->
<path d="M58 16 C66 13 74 18 73 25 C71 31 62 30 60 25 C58 22 55 19 58 16 Z" fill="{C}"/>
<path d="M24 31 C27 26 33 28 32 34 C31 39 25 39 23 36 Z" fill="{C}"/>
<path d="M60 70 C67 67 72 72 70 78 C68 83 61 82 59 77 Z" fill="{C}"/>
<!-- mõm -->
<ellipse cx="50" cy="56" rx="15" ry="9" fill="{D}" stroke="#0b1220" stroke-width="2.5"/>
<ellipse cx="44.5" cy="56" rx="2" ry="2.8" fill="#7f1d1d"/>
<ellipse cx="55.5" cy="56" rx="2" ry="2.8" fill="#7f1d1d"/>
<!-- miệng -->
<path d="M45 61.5 Q50 63.5 55 61.5" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<!-- mắt -->
<ellipse cx="38.5" cy="41" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="41" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="38.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="43.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="41" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="41" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="38.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="43.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'C' to "#1f2937", 'D' to "#f9a8d4", 'B' to "#ffffff")),
                MauVe.Look(mapOf('A' to "#d6a77a", 'S' to "#a16207", 'H' to "#fde68a", 'C' to "#78350f", 'D' to "#f9a8d4", 'B' to "#ffffff"), """<!-- vòng cổ -->
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M34 62.5 Q50 72.5 66 62.5" fill="none" stroke="#ef4444" stroke-width="3.6"/>
<circle cx="50" cy="71.2" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "cuu", "chú cừu lông xù", listOf("cừu", "sheep", "lamb"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- chân -->
<rect x="37" y="82" width="7" height="15" rx="2" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<rect x="56" y="82" width="7" height="15" rx="2" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<!-- thân (lông) -->
<circle cx="69" cy="79" r="8.8" fill="#0b1220"/>
<circle cx="65.4" cy="84.3" r="8.8" fill="#0b1220"/>
<circle cx="55.9" cy="87.6" r="8.8" fill="#0b1220"/>
<circle cx="44.1" cy="87.6" r="8.8" fill="#0b1220"/>
<circle cx="34.6" cy="84.3" r="8.8" fill="#0b1220"/>
<circle cx="31" cy="79" r="8.8" fill="#0b1220"/>
<circle cx="34.6" cy="73.7" r="8.8" fill="#0b1220"/>
<circle cx="44.1" cy="70.4" r="8.8" fill="#0b1220"/>
<circle cx="55.9" cy="70.4" r="8.8" fill="#0b1220"/>
<circle cx="65.4" cy="73.7" r="8.8" fill="#0b1220"/>
<circle cx="50" cy="79" r="17.8" fill="#0b1220"/>
<circle cx="69" cy="79" r="7" fill="{A}"/>
<circle cx="65.4" cy="84.3" r="7" fill="{A}"/>
<circle cx="55.9" cy="87.6" r="7" fill="{A}"/>
<circle cx="44.1" cy="87.6" r="7" fill="{A}"/>
<circle cx="34.6" cy="84.3" r="7" fill="{A}"/>
<circle cx="31" cy="79" r="7" fill="{A}"/>
<circle cx="34.6" cy="73.7" r="7" fill="{A}"/>
<circle cx="44.1" cy="70.4" r="7" fill="{A}"/>
<circle cx="55.9" cy="70.4" r="7" fill="{A}"/>
<circle cx="65.4" cy="73.7" r="7" fill="{A}"/>
<circle cx="50" cy="79" r="16" fill="{A}"/>
<ellipse cx="60" cy="83" rx="8" ry="4.5" fill="{S}"/>
<!-- tai -->
<ellipse cx="26" cy="47" rx="9.5" ry="5" transform="rotate(20 26 47)" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="74" cy="47" rx="9.5" ry="5" transform="rotate(-20 74 47)" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<!-- mặt -->
<ellipse cx="50" cy="50" rx="18.5" ry="18.5" fill="{B}" stroke="#0b1220" stroke-width="3.2"/>
<!-- lông đầu -->
<circle cx="30" cy="43" r="9.8" fill="#0b1220"/>
<circle cx="32.7" cy="34.5" r="9.8" fill="#0b1220"/>
<circle cx="40" cy="28.3" r="9.8" fill="#0b1220"/>
<circle cx="50" cy="26" r="9.8" fill="#0b1220"/>
<circle cx="60" cy="28.3" r="9.8" fill="#0b1220"/>
<circle cx="67.3" cy="34.5" r="9.8" fill="#0b1220"/>
<circle cx="70" cy="43" r="9.8" fill="#0b1220"/>
<circle cx="50" cy="26" r="10.8" fill="#0b1220"/>
<circle cx="30" cy="43" r="8" fill="{A}"/>
<circle cx="32.7" cy="34.5" r="8" fill="{A}"/>
<circle cx="40" cy="28.3" r="8" fill="{A}"/>
<circle cx="50" cy="26" r="8" fill="{A}"/>
<circle cx="60" cy="28.3" r="8" fill="{A}"/>
<circle cx="67.3" cy="34.5" r="8" fill="{A}"/>
<circle cx="70" cy="43" r="8" fill="{A}"/>
<circle cx="50" cy="26" r="9" fill="{A}"/>
<ellipse cx="40" cy="24" rx="4.6" ry="2.6" transform="rotate(-20 40 24)" fill="{H}"/>
<!-- mũi, miệng -->
<path d="M46.5 61 Q50 63.5 53.5 61" fill="none" stroke="#0b1220" stroke-width="1.8"/>
<path d="M50 59 L50 61.7" fill="none" stroke="#0b1220" stroke-width="1.8"/>
<!-- má hồng -->
<ellipse cx="38" cy="58" rx="3.6" ry="3" fill="{D}"/>
<ellipse cx="62" cy="58" rx="3.6" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="42" cy="51.5" rx="3.8" ry="5" fill="#0b1220"/>
<circle cx="40.3" cy="48.9" r="2" fill="#ffffff"/>
<circle cx="43.5" cy="54.3" r="0.9" fill="#ffffff"/>
<ellipse cx="58" cy="51.5" rx="3.8" ry="5" fill="#0b1220"/>
<circle cx="56.3" cy="48.9" r="2" fill="#ffffff"/>
<circle cx="59.5" cy="54.3" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#fde68a", 'C' to "#1f2937", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'B' to "#d6a77a", 'C' to "#78350f", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="50,70 43,65.8 43.7,74.9" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>
<polygon points="50,70 57,65.8 56.3,74.9" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>
<circle cx="50" cy="70" r="2.1" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>"""),
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'B' to "#fde68a", 'C' to "#1f2937", 'D' to "#f472b6"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "voi", "chú voi con", listOf("voi", "elephant"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- tai trái -->
<ellipse cx="20" cy="44" rx="15" ry="18" transform="rotate(-10 20 44)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="21" cy="44" rx="9" ry="12" transform="rotate(-10 21 44)" fill="{D}"/>
<!-- tai phải -->
<ellipse cx="80" cy="44" rx="15" ry="18" transform="rotate(10 80 44)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="79" cy="44" rx="9" ry="12" transform="rotate(10 79 44)" fill="{D}"/>
<!-- thân -->
<ellipse cx="50" cy="76" rx="22" ry="17" fill="{A}"/>
<ellipse cx="50" cy="79" rx="11" ry="10.2" fill="{B}"/>
<path d="M71.3 71.6 A22 17 0 0 1 46.2 92.7 A26.8 20.7 0 0 0 71.3 71.6 Z" fill="{S}"/>
<ellipse cx="50" cy="76" rx="22" ry="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân trước -->
<ellipse cx="40.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="38.5" y1="92.5" x2="38.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="42.5" y1="92.5" x2="42.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<ellipse cx="59.5" cy="91" rx="7.2" ry="5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="57.5" y1="92.5" x2="57.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<line x1="61.5" y1="92.5" x2="61.5" y2="95" stroke="#0b1220" stroke-width="1.5"/>
<!-- đầu -->
<ellipse cx="50" cy="40" rx="30" ry="26" fill="{A}"/>
<path d="M79.7 36.4 A30 26 0 0 1 40.7 64.7 A36 31.2 0 0 0 79.7 36.4 Z" fill="{S}"/>
<ellipse cx="34.4" cy="24.4" rx="6" ry="3.4" transform="rotate(-30 34.4 24.4)" fill="{H}"/>
<ellipse cx="50" cy="40" rx="30" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- ngà -->
<path d="M41 57 Q38 63 41.5 66 Q42.5 61 44.5 58.5 Z" fill="#ffffff" stroke="#0b1220" stroke-width="1.8"/>
<path d="M59 57 Q62 63 58.5 66 Q57.5 61 55.5 58.5 Z" fill="#ffffff" stroke="#0b1220" stroke-width="1.8"/>
<!-- vòi -->
<path d="M44 46 C44 56 46 64 49 70 C51 74 56 74 57 70 C57.5 68 55 67 54 68.5 C52 66 52 58 56 46 Z" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="47" y1="58" x2="52.5" y2="58" stroke="{S}" stroke-width="1.4"/>
<line x1="48" y1="63" x2="53" y2="63" stroke="{S}" stroke-width="1.4"/>
<!-- má hồng -->
<ellipse cx="29" cy="53" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="71" cy="53" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="38.5" cy="41" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="38.5" cy="41" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="36.8" cy="38.4" r="2" fill="#ffffff"/>
<circle cx="40" cy="43.8" r="0.9" fill="#ffffff"/>
<ellipse cx="61.5" cy="41" rx="6.6" ry="8" fill="{K}"/>
<ellipse cx="61.5" cy="41" rx="4.8" ry="6.2" fill="#0b1220"/>
<circle cx="59.8" cy="38.4" r="2" fill="#ffffff"/>
<circle cx="63" cy="43.8" r="0.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#94a3b8", 'S' to "#475569", 'H' to "#e5e7eb", 'B' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="50,15 40,9 41,22" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>
<polygon points="50,15 60,9 59,22" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>
<circle cx="50" cy="15" r="3" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "ga", "chú gà mái", listOf("gà", "gà con", "gà mái", "gà trống", "chicken", "hen", "chick", "rooster"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- mào -->
<circle cx="42" cy="24" r="7.8" fill="#0b1220"/>
<circle cx="50" cy="19.5" r="8.8" fill="#0b1220"/>
<circle cx="58" cy="24" r="7.8" fill="#0b1220"/>
<circle cx="42" cy="24" r="6" fill="#ef4444"/>
<circle cx="50" cy="19.5" r="7" fill="#ef4444"/>
<circle cx="58" cy="24" r="6" fill="#ef4444"/>
<!-- chân -->
<path d="M42 86 L42 94" fill="none" stroke="#0b1220" stroke-width="5.8"/>
<path d="M42 86 L42 94" fill="none" stroke="#f97316" stroke-width="2.6"/>
<path d="M58 86 L58 94" fill="none" stroke="#0b1220" stroke-width="5.8"/>
<path d="M58 86 L58 94" fill="none" stroke="#f97316" stroke-width="2.6"/>
<path d="M37.5 96.5 L42 94 L46.5 96.5" fill="none" stroke="#0b1220" stroke-width="5"/>
<path d="M37.5 96.5 L42 94 L46.5 96.5" fill="none" stroke="#f97316" stroke-width="2.2"/>
<path d="M53.5 96.5 L58 94 L62.5 96.5" fill="none" stroke="#0b1220" stroke-width="5"/>
<path d="M53.5 96.5 L58 94 L62.5 96.5" fill="none" stroke="#f97316" stroke-width="2.2"/>
<!-- thân -->
<ellipse cx="50" cy="58" rx="30" ry="32" fill="{A}"/>
<path d="M79.5 52.4 A30 32 0 0 1 42.2 88.9 A36 38.4 0 0 0 79.5 52.4 Z" fill="{S}"/>
<ellipse cx="36" cy="37" rx="6" ry="3.4" transform="rotate(-35 36 37)" fill="{H}"/>
<ellipse cx="50" cy="58" rx="30" ry="32" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- cánh trái -->
<ellipse cx="23" cy="64" rx="7.5" ry="12.5" transform="rotate(22 23 64)" fill="{A}" stroke="#0b1220" stroke-width="3.2"/>
<!-- cánh phải -->
<ellipse cx="77" cy="64" rx="7.5" ry="12.5" transform="rotate(-22 77 64)" fill="{A}" stroke="#0b1220" stroke-width="3.2"/>
<!-- má hồng -->
<ellipse cx="33" cy="57" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="67" cy="57" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="40" cy="46" rx="6" ry="7.2" fill="{K}"/>
<ellipse cx="40" cy="46" rx="4.2" ry="5.4" fill="#0b1220"/>
<circle cx="38.3" cy="43.4" r="2" fill="#ffffff"/>
<circle cx="41.5" cy="48.8" r="0.9" fill="#ffffff"/>
<ellipse cx="60" cy="46" rx="6" ry="7.2" fill="{K}"/>
<ellipse cx="60" cy="46" rx="4.2" ry="5.4" fill="#0b1220"/>
<circle cx="58.3" cy="43.4" r="2" fill="#ffffff"/>
<circle cx="61.5" cy="48.8" r="0.9" fill="#ffffff"/>
<!-- mỏ -->
<polygon points="44.5,55.5 50,52.5 55.5,55.5 50,62" fill="#f97316" stroke="#0b1220" stroke-width="2"/>
<!-- yếm -->
<ellipse cx="50" cy="65.5" rx="2.8" ry="3.8" fill="#ef4444" stroke="#0b1220" stroke-width="1.6"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#d6a77a", 'S' to "#a16207", 'H' to "#fde68a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="36,30 29,25.8 29.7,34.9" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>
<polygon points="36,30 43,25.8 42.3,34.9" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>
<circle cx="36" cy="30" r="2.1" fill="#f472b6" stroke="#0b1220" stroke-width="2"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "vit", "chú vịt vàng", listOf("vịt", "vịt con", "duck", "duckling"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M25 63 L10 45 Q21 50 33 56 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- thân -->
<ellipse cx="50" cy="67" rx="32" ry="21" fill="{A}"/>
<path d="M81.9 65.2 A32 21 0 0 1 39.1 86.7 A38.4 25.2 0 0 0 81.9 65.2 Z" fill="{S}"/>
<ellipse cx="50" cy="67" rx="32" ry="21" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- cánh -->
<path d="M26 59 Q42 80 62 63 Q46 68 26 59 Z" fill="{S}" stroke="#0b1220" stroke-width="2.2"/>
<!-- đầu -->
<circle cx="66" cy="36" r="17" fill="{A}"/>
<path d="M82.7 33 A17 17 0 0 1 63 52.7 A20.7 20.7 0 0 0 82.7 33 Z" fill="{S}"/>
<ellipse cx="58" cy="27" rx="4.5" ry="2.6" transform="rotate(-35 58 27)" fill="{H}"/>
<circle cx="66" cy="36" r="17" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- mỏ -->
<path d="M78 38 Q92 33 96 40 Q91 47 78 45 Z" fill="#f97316" stroke="#0b1220" stroke-width="2.6"/>
<path d="M80 41.6 Q88 42.2 94.5 40.6" fill="none" stroke="#c2410c" stroke-width="1.4"/>
<!-- má -->
<ellipse cx="73" cy="45.5" rx="3.6" ry="2.3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="70" cy="32" rx="3.8" ry="5" fill="#0b1220"/>
<circle cx="68.7" cy="29.9" r="1.6" fill="#ffffff"/>
<circle cx="71.1" cy="34.2" r="0.8" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="64,19 57,14.8 57.7,23.9" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>
<polygon points="64,19 71,14.8 70.3,23.9" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>
<circle cx="64" cy="19" r="2.1" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "ca", "chú cá nhỏ", listOf("cá", "cá vàng", "cá con", "fish", "goldfish"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- vây đuôi -->
<path d="M28 50 L9 32 Q4 50 9 68 Z" fill="{C}" stroke="#0b1220" stroke-width="3.5"/>
<!-- vây lưng -->
<path d="M36 34 Q45 6 70 30 Z" fill="{C}" stroke="#0b1220" stroke-width="3.5"/>
<!-- vây bụng -->
<path d="M45 70 Q50 85 63 72 Z" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<!-- thân -->
<ellipse cx="55" cy="50" rx="32" ry="24" fill="{A}"/>
<ellipse cx="55" cy="61" rx="22" ry="8.5" fill="{B}"/>
<path d="M86.9 47.9 A32 24 0 0 1 43 72.3 A38.4 28.8 0 0 0 86.9 47.9 Z" fill="{S}"/>
<ellipse cx="46" cy="35.5" rx="9" ry="3.4" transform="rotate(-12 46 35.5)" fill="{H}"/>
<ellipse cx="55" cy="50" rx="32" ry="24" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- vảy -->
<path d="M39 44 Q43.5 49 39 54" fill="none" stroke="{S}" stroke-width="2.2"/>
<path d="M47 41 Q52 48 47 55" fill="none" stroke="{S}" stroke-width="2.2"/>
<!-- mang -->
<path d="M63.5 38 Q58 49 63.5 60" fill="none" stroke="{S}" stroke-width="2.2"/>
<!-- mắt -->
<circle cx="72" cy="44" r="7.5" fill="#ffffff" stroke="#0b1220" stroke-width="2.5"/>
<circle cx="73.6" cy="44.6" r="4.3" fill="#0b1220"/>
<circle cx="72.2" cy="42.8" r="1.6" fill="#ffffff"/>
<!-- má -->
<ellipse cx="76.5" cy="54.5" rx="3.4" ry="2.2" fill="{D}"/>
<!-- miệng -->
<path d="M84.5 52.5 Q88.5 55 85.5 57.5" fill="none" stroke="#0b1220" stroke-width="2"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'B' to "#fdba74", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'B' to "#a5f3fc", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'B' to "#fef08a", 'C' to "#f97316", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'B' to "#f9a8d4", 'C' to "#38bdf8", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0, 'B' to 0)
        ),
        MauVe.Mau(
            "ech", "chú ếch xanh", listOf("ếch", "nhái", "cóc", "frog", "toad"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- chân sau -->
<ellipse cx="17" cy="74" rx="9" ry="13" transform="rotate(-25 17 74)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="83" cy="74" rx="9" ry="13" transform="rotate(25 83 74)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- u mắt -->
<circle cx="33" cy="28" r="12.5" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="67" cy="28" r="12.5" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- thân -->
<ellipse cx="50" cy="56" rx="36" ry="26" fill="{A}"/>
<ellipse cx="50" cy="70" rx="21" ry="11" fill="{B}"/>
<path d="M85.9 53.7 A36 26 0 0 1 37.7 80.4 A43.2 31.2 0 0 0 85.9 53.7 Z" fill="{S}"/>
<ellipse cx="50" cy="56" rx="36" ry="26" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="33" cy="28" r="10.7" fill="{A}"/>
<circle cx="67" cy="28" r="10.7" fill="{A}"/>
<ellipse cx="26" cy="22" rx="4" ry="2.4" transform="rotate(-30 26 22)" fill="{H}"/>
<!-- mắt -->
<circle cx="33" cy="28" r="7.6" fill="#ffffff"/>
<circle cx="67" cy="28" r="7.6" fill="#ffffff"/>
<circle cx="34" cy="29" r="4.6" fill="#0b1220"/>
<circle cx="66" cy="29" r="4.6" fill="#0b1220"/>
<circle cx="32.6" cy="27.2" r="1.6" fill="#ffffff"/>
<circle cx="64.6" cy="27.2" r="1.6" fill="#ffffff"/>
<!-- miệng -->
<path d="M33 52 Q50 64 67 52" fill="none" stroke="#0b1220" stroke-width="2.2"/>
<!-- má hồng -->
<ellipse cx="26" cy="54" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="74" cy="54" rx="4.8" ry="3" fill="{D}"/>
<!-- chân trước -->
<ellipse cx="36" cy="83" rx="9" ry="5.5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="64" cy="83" rx="9" ry="5.5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<line x1="33" y1="85" x2="33" y2="88" stroke="#0b1220" stroke-width="1.5"/>
<line x1="38" y1="85" x2="38" y2="88" stroke="#0b1220" stroke-width="1.5"/>
<line x1="62" y1="85" x2="62" y2="88" stroke="#0b1220" stroke-width="1.5"/>
<line x1="67" y1="85" x2="67" y2="88" stroke="#0b1220" stroke-width="1.5"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'B' to "#fef08a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'B' to "#a5f3fc", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'B' to "#fef08a", 'D' to "#f9a8d4"), """<!-- nơ -->
<polygon points="50,34 42,29.2 42.8,39.6" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<polygon points="50,34 58,29.2 57.2,39.6" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="50" cy="34" r="2.4" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "rua", "chú rùa con", listOf("rùa", "turtle", "tortoise"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<polygon points="20,66 7,71 20,73" fill="{B}" stroke="#0b1220" stroke-width="2.5"/>
<!-- chân -->
<ellipse cx="28" cy="75" rx="8.5" ry="7" fill="{B}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="68" cy="75" rx="8.5" ry="7" fill="{B}" stroke="#0b1220" stroke-width="3"/>
<!-- đầu -->
<circle cx="84.5" cy="51" r="13" fill="{B}" stroke="#0b1220" stroke-width="3.5"/>
<!-- mai -->
<path d="M16 68 Q16 25 50 24 Q84 25 84 68 Z" fill="{A}"/>
<path d="M84 68 Q84 41 66 30 Q79 45 77 68 Z" fill="{S}"/>
<ellipse cx="33" cy="37" rx="9" ry="4" transform="rotate(-32 33 37)" fill="{H}"/>
<polygon points="58.7,42 58.7,52 50,57 41.3,52 41.3,42 50,37" fill="{H}" stroke="{S}" stroke-width="2.4"/>
<line x1="41.3" y1="52" x2="27" y2="62" stroke="{S}" stroke-width="2.4"/>
<line x1="58.7" y1="52" x2="73" y2="62" stroke="{S}" stroke-width="2.4"/>
<line x1="41.3" y1="42" x2="27" y2="35" stroke="{S}" stroke-width="2.4"/>
<line x1="58.7" y1="42" x2="73" y2="35" stroke="{S}" stroke-width="2.4"/>
<line x1="50" y1="37" x2="50" y2="25" stroke="{S}" stroke-width="2.4"/>
<path d="M16 68 Q16 25 50 24 Q84 25 84 68 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- viền mai -->
<rect x="12" y="63.5" width="76" height="8" rx="4" fill="{S}" stroke="#0b1220" stroke-width="3"/>
<!-- mắt -->
<ellipse cx="88" cy="47.5" rx="3.2" ry="4.3" fill="#0b1220"/>
<circle cx="86.7" cy="45.4" r="1.6" fill="#ffffff"/>
<circle cx="89.1" cy="49.7" r="0.8" fill="#ffffff"/>
<!-- miệng -->
<path d="M86 56 Q90.5 58.5 95 55" fill="none" stroke="#0b1220" stroke-width="1.8"/>
<ellipse cx="82.5" cy="54" rx="2.8" ry="1.8" fill="{D}"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#a16207", 'S' to "#78350f", 'H' to "#d6a77a", 'B' to "#86efac", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'B' to "#fef08a", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "ran", "chú rắn cuộn", listOf("rắn", "snake"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- khoanh dưới -->
<ellipse cx="50" cy="82" rx="32" ry="11" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="56" cy="85.5" rx="19" ry="4.5" fill="{S}"/>
<!-- khoanh giữa -->
<ellipse cx="50" cy="70" rx="24" ry="9" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- thân ngóc lên -->
<path d="M61 69 C67 58 58 50 50 46" fill="none" stroke="#0b1220" stroke-width="17"/>
<path d="M61 69 C67 58 58 50 50 46" fill="none" stroke="{A}" stroke-width="11"/>
<!-- đốm -->
<circle cx="29" cy="80" r="2.4" fill="{C}"/>
<circle cx="42" cy="85" r="2.4" fill="{C}"/>
<circle cx="71" cy="80" r="2.4" fill="{C}"/>
<circle cx="37" cy="69" r="2.2" fill="{C}"/>
<circle cx="51" cy="73" r="2.2" fill="{C}"/>
<circle cx="62.5" cy="58" r="2.2" fill="{C}"/>
<!-- đầu -->
<ellipse cx="50" cy="36" rx="18" ry="13.5" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="42" cy="29.5" rx="5" ry="2.6" transform="rotate(-20 42 29.5)" fill="{H}"/>
<!-- lưỡi -->
<path d="M50 49 L50 55.5 M50 55.5 L47 59 M50 55.5 L53 59" fill="none" stroke="#ef4444" stroke-width="2"/>
<!-- má hồng -->
<ellipse cx="38" cy="41" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="62" cy="41" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="42.5" cy="35" rx="3.8" ry="4.8" fill="#0b1220"/>
<circle cx="40.8" cy="32.4" r="2" fill="#ffffff"/>
<circle cx="44" cy="37.8" r="0.9" fill="#ffffff"/>
<ellipse cx="57.5" cy="35" rx="3.8" ry="4.8" fill="#0b1220"/>
<circle cx="55.8" cy="32.4" r="2" fill="#ffffff"/>
<circle cx="59" cy="37.8" r="0.9" fill="#ffffff"/>
<!-- miệng -->
<path d="M46 44 Q50 46.5 54 44" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'C' to "#78350f", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "khung_long", "chú khủng long con", listOf("khủng long", "dino", "dinosaur", "t-rex", "trex"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- đuôi -->
<path d="M30 70 C18 73 8 81 3 91 C16 89 29 85 39 80 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- gai lưng -->
<polygon points="25.6,71.4 15.1,65.4 26.6,61.5" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="26,63.2 19.6,53 31.5,55" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="30.6,55.9 29.1,43.9 39.1,50.8" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="40.4,28.6 35.9,18.6 46.3,22" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="49.1,20.3 49.9,9.4 57.4,17.3" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="61.8,16.8 66.9,7.1 70.6,17.4" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<!-- thân -->
<ellipse cx="47" cy="68" rx="23" ry="20" fill="{A}"/>
<ellipse cx="54" cy="74" rx="12" ry="11" fill="{B}"/>
<path d="M69.7 64.5 A23 20 0 0 1 43 87.7 A28.1 24.4 0 0 0 69.7 64.5 Z" fill="{S}"/>
<ellipse cx="47" cy="68" rx="23" ry="20" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân -->
<rect x="33" y="80" width="10" height="15" rx="3" fill="{A}" stroke="#0b1220" stroke-width="3.2"/>
<rect x="51" y="80" width="10" height="15" rx="3" fill="{A}" stroke="#0b1220" stroke-width="3.2"/>
<!-- đầu -->
<path d="M40 40 C38 22 52 14 66 16 C80 18 92 26 92 40 C92 50 84 54 72 54 C60 56 44 54 40 40 Z" fill="{A}"/>
<path d="M92 40 C92 50 84 54 72 54 C64 55 54 54 47 50 C58 50 74 50 84 44 C88 42 91 40 92 40 Z" fill="{S}"/>
<ellipse cx="54" cy="22" rx="6" ry="3" transform="rotate(-15 54 22)" fill="{H}"/>
<path d="M40 40 C38 22 52 14 66 16 C80 18 92 26 92 40 C92 50 84 54 72 54 C60 56 44 54 40 40 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- tay -->
<ellipse cx="62" cy="64" rx="6" ry="3.4" transform="rotate(35 62 64)" fill="{A}" stroke="#0b1220" stroke-width="2.6"/>
<!-- mắt -->
<ellipse cx="68" cy="30" rx="4.2" ry="5.6" fill="#0b1220"/>
<circle cx="66.7" cy="27.9" r="1.6" fill="#ffffff"/>
<circle cx="69.1" cy="32.2" r="0.8" fill="#ffffff"/>
<!-- mũi -->
<ellipse cx="86" cy="33" rx="1.3" ry="1.8" fill="#0b1220"/>
<!-- miệng -->
<path d="M68 45 Q79 50 89 44" fill="none" stroke="#0b1220" stroke-width="2"/>
<polygon points="74,47 76,51.5 78,47.8" fill="#ffffff" stroke="#0b1220" stroke-width="1.2"/>
<!-- má -->
<ellipse cx="73" cy="39" rx="3.6" ry="2.4" fill="{D}"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'B' to "#fef08a", 'C' to "#f97316", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'B' to "#a5f3fc", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'B' to "#f9a8d4", 'C' to "#facc15", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "rong", "chú rồng con", listOf("rồng", "dragon"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- cánh -->
<path d="M44 58 L3 26 Q11 33 13 41 L11 7 Q21 19 23 30 L33 5 Q37 27 47 50 Z" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<line x1="44" y1="58" x2="11" y2="7" stroke="#0b1220" stroke-width="1.8"/>
<line x1="44" y1="58" x2="33" y2="5" stroke="#0b1220" stroke-width="1.8"/>
<!-- đuôi -->
<path d="M30 70 C18 73 8 81 3 91 C16 89 29 85 39 80 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- gai lưng -->
<polygon points="25.6,71.4 15.1,65.4 26.6,61.5" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="26,63.2 19.6,53 31.5,55" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="30.6,55.9 29.1,43.9 39.1,50.8" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="40.4,28.6 35.9,18.6 46.3,22" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="49.1,20.3 49.9,9.4 57.4,17.3" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="61.8,16.8 66.9,7.1 70.6,17.4" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<!-- sừng -->
<polygon points="60,18 58,4 67,16" fill="#fef08a" stroke="#0b1220" stroke-width="2.4"/>
<polygon points="70,18 72,5 77,19" fill="#fef08a" stroke="#0b1220" stroke-width="2.4"/>
<!-- thân -->
<ellipse cx="47" cy="68" rx="23" ry="20" fill="{A}"/>
<ellipse cx="54" cy="74" rx="12" ry="11" fill="{B}"/>
<path d="M69.7 64.5 A23 20 0 0 1 43 87.7 A28.1 24.4 0 0 0 69.7 64.5 Z" fill="{S}"/>
<ellipse cx="47" cy="68" rx="23" ry="20" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân -->
<rect x="33" y="80" width="10" height="15" rx="3" fill="{A}" stroke="#0b1220" stroke-width="3.2"/>
<rect x="51" y="80" width="10" height="15" rx="3" fill="{A}" stroke="#0b1220" stroke-width="3.2"/>
<!-- đầu -->
<path d="M40 40 C38 22 52 14 66 16 C80 18 92 26 92 40 C92 50 84 54 72 54 C60 56 44 54 40 40 Z" fill="{A}"/>
<path d="M92 40 C92 50 84 54 72 54 C64 55 54 54 47 50 C58 50 74 50 84 44 C88 42 91 40 92 40 Z" fill="{S}"/>
<ellipse cx="54" cy="22" rx="6" ry="3" transform="rotate(-15 54 22)" fill="{H}"/>
<path d="M40 40 C38 22 52 14 66 16 C80 18 92 26 92 40 C92 50 84 54 72 54 C60 56 44 54 40 40 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- tay -->
<ellipse cx="62" cy="64" rx="6" ry="3.4" transform="rotate(35 62 64)" fill="{A}" stroke="#0b1220" stroke-width="2.6"/>
<!-- mắt -->
<ellipse cx="68" cy="30" rx="4.2" ry="5.6" fill="#0b1220"/>
<circle cx="66.7" cy="27.9" r="1.6" fill="#ffffff"/>
<circle cx="69.1" cy="32.2" r="0.8" fill="#ffffff"/>
<!-- mũi -->
<ellipse cx="86" cy="33" rx="1.3" ry="1.8" fill="#0b1220"/>
<!-- miệng -->
<path d="M68 45 Q79 50 89 44" fill="none" stroke="#0b1220" stroke-width="2"/>
<polygon points="74,47 76,51.5 78,47.8" fill="#ffffff" stroke="#0b1220" stroke-width="1.2"/>
<!-- má -->
<ellipse cx="73" cy="39" rx="3.6" ry="2.4" fill="{D}"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'B' to "#fef08a", 'C' to "#f97316", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'B' to "#fef08a", 'C' to "#38bdf8", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'B' to "#f9a8d4", 'C' to "#facc15", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "ong", "chú ong vàng", listOf("ong", "ong mật", "bee"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- ngòi -->
<polygon points="46,82 54,82 50,92" fill="#1f2937" stroke="#0b1220" stroke-width="2.4"/>
<!-- cánh -->
<ellipse cx="20" cy="36" rx="9" ry="15" transform="rotate(-55 20 36)" fill="#a5f3fc" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="80" cy="36" rx="9" ry="15" transform="rotate(55 80 36)" fill="#a5f3fc" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="18" cy="33" rx="3.4" ry="6" transform="rotate(-55 18 33)" fill="#ffffff"/>
<ellipse cx="78" cy="33" rx="3.4" ry="6" transform="rotate(55 78 33)" fill="#ffffff"/>
<!-- râu -->
<path d="M43 33 Q40 22 34 17" fill="none" stroke="#0b1220" stroke-width="2.2"/>
<circle cx="33.5" cy="16" r="3" fill="#0b1220"/>
<path d="M57 33 Q60 22 66 17" fill="none" stroke="#0b1220" stroke-width="2.2"/>
<circle cx="66.5" cy="16" r="3" fill="#0b1220"/>
<!-- thân -->
<ellipse cx="50" cy="58" rx="30" ry="27" fill="{A}"/>
<polygon points="21.3,66 21.7,67.1 22.2,68.2 22.7,69.2 23.3,70.3 24,71.4 24.7,72.5 75.3,72.5 76,71.4 76.7,70.3 77.3,69.2 77.8,68.2 78.3,67.1 78.7,66" fill="{C}"/>
<polygon points="29.3,77.5 30.4,78.4 31.6,79.3 33,80.2 34.6,81.2 36.4,82.1 38.7,83 61.3,83 63.6,82.1 65.4,81.2 67,80.2 68.4,79.3 69.6,78.4 70.7,77.5" fill="{C}"/>
<path d="M79.5 53.3 A30 27 0 0 1 44.8 84.6 A36.6 32.9 0 0 0 79.5 53.3 Z" fill="{S}"/>
<ellipse cx="36" cy="41" rx="6" ry="3.4" transform="rotate(-30 36 41)" fill="{H}"/>
<ellipse cx="50" cy="58" rx="30" ry="27" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- má hồng -->
<ellipse cx="32" cy="59" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="68" cy="59" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="40" cy="51" rx="6" ry="7.2" fill="{K}"/>
<ellipse cx="40" cy="51" rx="4.2" ry="5.4" fill="#0b1220"/>
<circle cx="38.3" cy="48.4" r="2" fill="#ffffff"/>
<circle cx="41.5" cy="53.8" r="0.9" fill="#ffffff"/>
<ellipse cx="60" cy="51" rx="6" ry="7.2" fill="{K}"/>
<ellipse cx="60" cy="51" rx="4.2" ry="5.4" fill="#0b1220"/>
<circle cx="58.3" cy="48.4" r="2" fill="#ffffff"/>
<circle cx="61.5" cy="53.8" r="0.9" fill="#ffffff"/>
<!-- miệng -->
<path d="M45.5 60 Q50 64 54.5 60" fill="none" stroke="#0b1220" stroke-width="1.9"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'C' to "#1f2937", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'C' to "#1f2937", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "buom", "chú bướm", listOf("bướm", "bươm bướm", "butterfly"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- cánh trên -->
<ellipse cx="29" cy="36" rx="22" ry="17" transform="rotate(-35 29 36)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="71" cy="36" rx="22" ry="17" transform="rotate(35 71 36)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- cánh dưới -->
<ellipse cx="33" cy="67" rx="15" ry="13" transform="rotate(25 33 67)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="67" cy="67" rx="15" ry="13" transform="rotate(-25 67 67)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- hoa văn -->
<ellipse cx="27" cy="34" rx="10" ry="7" transform="rotate(-35 27 34)" fill="{B}"/>
<ellipse cx="73" cy="34" rx="10" ry="7" transform="rotate(35 73 34)" fill="{B}"/>
<circle cx="33" cy="68" r="5.5" fill="{C}"/>
<circle cx="67" cy="68" r="5.5" fill="{C}"/>
<circle cx="15" cy="27" r="2.6" fill="#ffffff"/>
<circle cx="85" cy="27" r="2.6" fill="#ffffff"/>
<circle cx="22" cy="47" r="2.2" fill="#ffffff"/>
<circle cx="78" cy="47" r="2.2" fill="#ffffff"/>
<!-- thân -->
<ellipse cx="50" cy="58" rx="5.5" ry="22" fill="#1f2937" stroke="#0b1220" stroke-width="2.5"/>
<circle cx="50" cy="31" r="8" fill="#1f2937" stroke="#0b1220" stroke-width="2.5"/>
<!-- râu -->
<path d="M47 25 Q42 13 34 10" fill="none" stroke="#0b1220" stroke-width="2"/>
<circle cx="34" cy="10" r="2.6" fill="#0b1220"/>
<path d="M53 25 Q58 13 66 10" fill="none" stroke="#0b1220" stroke-width="2"/>
<circle cx="66" cy="10" r="2.6" fill="#0b1220"/>
<!-- mắt -->
<circle cx="47" cy="30.5" r="1.7" fill="#ffffff"/>
<circle cx="53" cy="30.5" r="1.7" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'B' to "#a5f3fc", 'C' to "#1d4ed8", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'B' to "#fdba74", 'C' to "#1f2937", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'B' to "#ffffff", 'C' to "#f472b6", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'B' to "#fef08a", 'C' to "#f97316", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0, 'B' to 0, 'C' to 2)
        ),
        MauVe.Mau(
            "canh_cut", "chú chim cánh cụt", listOf("chim cánh cụt", "cánh cụt", "penguin"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- chân -->
<ellipse cx="40" cy="92" rx="8" ry="4" fill="#f97316" stroke="#0b1220" stroke-width="2.5"/>
<ellipse cx="60" cy="92" rx="8" ry="4" fill="#f97316" stroke="#0b1220" stroke-width="2.5"/>
<!-- cánh -->
<ellipse cx="22" cy="61" rx="7" ry="16" transform="rotate(20 22 61)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="78" cy="61" rx="7" ry="16" transform="rotate(-20 78 61)" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- thân -->
<ellipse cx="50" cy="56" rx="28" ry="36" fill="{A}"/>
<path d="M77.6 49.7 A28 36 0 0 1 45.1 91.5 A33.6 43.2 0 0 0 77.6 49.7 Z" fill="{S}"/>
<ellipse cx="36" cy="31" rx="6" ry="3.4" transform="rotate(-35 36 31)" fill="{H}"/>
<!-- bụng, mặt trắng -->
<ellipse cx="50" cy="67" rx="19" ry="23" fill="{B}"/>
<path d="M50 41 C44 31 30 34 31 46 C32 54 39 57 44 59 L56 59 C61 57 68 54 69 46 C70 34 56 31 50 41 Z" fill="{B}"/>
<ellipse cx="50" cy="56" rx="28" ry="36" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- má hồng -->
<ellipse cx="37" cy="54" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="63" cy="54" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="42" cy="47" rx="3.8" ry="5" fill="#0b1220"/>
<circle cx="40.3" cy="44.4" r="2" fill="#ffffff"/>
<circle cx="43.5" cy="49.8" r="0.9" fill="#ffffff"/>
<ellipse cx="58" cy="47" rx="3.8" ry="5" fill="#0b1220"/>
<circle cx="56.3" cy="44.4" r="2" fill="#ffffff"/>
<circle cx="59.5" cy="49.8" r="0.9" fill="#ffffff"/>
<!-- mỏ -->
<polygon points="45.5,51.5 54.5,51.5 50,57.5" fill="#f97316" stroke="#0b1220" stroke-width="2"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#1f2937", 'S' to "#0b1220", 'H' to "#475569", 'B' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#1d4ed8", 'S' to "#1e3a8a", 'H' to "#38bdf8", 'B' to "#ffffff", 'D' to "#f9a8d4"), """<!-- vòng cổ -->
<path d="M33 64 Q50 73 67 64" fill="none" stroke="#0b1220" stroke-width="7.2"/>
<path d="M33 64 Q50 73 67 64" fill="none" stroke="#ef4444" stroke-width="3.6"/>
<circle cx="50" cy="72" r="3.4" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "cu", "chú cú mèo", listOf("cú", "cú mèo", "chim cú", "owl"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- tai -->
<polygon points="25,32 21,8 41,21" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<polygon points="75,32 79,8 59,21" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- cánh -->
<ellipse cx="22" cy="62" rx="9" ry="18" transform="rotate(12 22 62)" fill="{S}" stroke="#0b1220" stroke-width="3.5"/>
<ellipse cx="78" cy="62" rx="9" ry="18" transform="rotate(-12 78 62)" fill="{S}" stroke="#0b1220" stroke-width="3.5"/>
<!-- chân -->
<path d="M40 88 L38 95 M40 88 L42 95" fill="none" stroke="#0b1220" stroke-width="5"/>
<path d="M40 88 L38 95 M40 88 L42 95" fill="none" stroke="#f97316" stroke-width="2.2"/>
<path d="M60 88 L58 95 M60 88 L62 95" fill="none" stroke="#0b1220" stroke-width="5"/>
<path d="M60 88 L58 95 M60 88 L62 95" fill="none" stroke="#f97316" stroke-width="2.2"/>
<!-- thân -->
<ellipse cx="50" cy="56" rx="30" ry="34" fill="{A}"/>
<ellipse cx="50" cy="72" rx="16" ry="16" fill="{B}"/>
<path d="M79.5 50.1 A30 34 0 0 1 44.8 89.5 A36 40.8 0 0 0 79.5 50.1 Z" fill="{S}"/>
<path d="M43 68 L45.5 71.5 L48 68 M52 68 L54.5 71.5 L57 68 M47.5 76 L50 79.5 L52.5 76" fill="none" stroke="{S}" stroke-width="1.8"/>
<ellipse cx="50" cy="56" rx="30" ry="34" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- vòng mắt -->
<circle cx="38" cy="44" r="12" fill="{B}" stroke="#0b1220" stroke-width="2.5"/>
<circle cx="62" cy="44" r="12" fill="{B}" stroke="#0b1220" stroke-width="2.5"/>
<!-- mắt -->
<circle cx="38" cy="45" r="7" fill="#0b1220"/>
<circle cx="62" cy="45" r="7" fill="#0b1220"/>
<circle cx="35.8" cy="42.2" r="2.4" fill="#ffffff"/>
<circle cx="59.8" cy="42.2" r="2.4" fill="#ffffff"/>
<circle cx="40.4" cy="48" r="1.1" fill="#ffffff"/>
<circle cx="64.4" cy="48" r="1.1" fill="#ffffff"/>
<!-- mỏ -->
<polygon points="46,53 54,53 50,60.5" fill="#f97316" stroke="#0b1220" stroke-width="2"/>
<!-- má hồng -->
<ellipse cx="31" cy="57" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="69" cy="57" rx="4.8" ry="3" fill="{D}"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#a16207", 'S' to "#78350f", 'H' to "#d6a77a", 'B' to "#fde68a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#94a3b8", 'S' to "#475569", 'H' to "#e5e7eb", 'B' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#94a3b8", 'H' to "#ffffff", 'B' to "#ffffff", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "cay", "cái cây xanh", listOf("cây", "cái cây", "cây xanh", "cây cối", "tree"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- thân cây -->
<path d="M41 96 L44 60 L56 60 L59 96 Z" fill="#a16207" stroke="#0b1220" stroke-width="3.5"/>
<path d="M53 62 L56 62 L58.5 94 L54 94 Z" fill="#78350f"/>
<!-- tán lá -->
<circle cx="50" cy="36" r="23.8" fill="#0b1220"/>
<circle cx="29" cy="47" r="16.8" fill="#0b1220"/>
<circle cx="71" cy="47" r="16.8" fill="#0b1220"/>
<circle cx="35" cy="24" r="14.8" fill="#0b1220"/>
<circle cx="65" cy="24" r="14.8" fill="#0b1220"/>
<circle cx="50" cy="55" r="17.8" fill="#0b1220"/>
<circle cx="50" cy="36" r="22" fill="{A}"/>
<circle cx="29" cy="47" r="15" fill="{A}"/>
<circle cx="71" cy="47" r="15" fill="{A}"/>
<circle cx="35" cy="24" r="13" fill="{A}"/>
<circle cx="65" cy="24" r="13" fill="{A}"/>
<circle cx="50" cy="55" r="16" fill="{A}"/>
<circle cx="60" cy="58" r="12" fill="{S}"/>
<circle cx="73" cy="50" r="9" fill="{S}"/>
<circle cx="50" cy="36" r="20" fill="{A}"/>
<circle cx="35" cy="25" r="6" fill="{H}"/>
<circle cx="28" cy="44" r="4.5" fill="{H}"/>
<circle cx="50" cy="18" r="4" fill="{H}"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'D' to "#f9a8d4"), """<!-- quả -->
<circle cx="38" cy="38" r="4.2" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="60" cy="30" r="4.2" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="66" cy="52" r="4.2" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="44" cy="56" r="4.2" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="28" cy="50" r="4.2" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>"""),
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0), weak = true
        ),
        MauVe.Mau(
            "hoa", "bông hoa", listOf("hoa", "bông hoa", "đóa hoa", "flower"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- thân -->
<path d="M50 96 Q47 76 50 52" fill="none" stroke="#0b1220" stroke-width="9"/>
<path d="M50 96 Q47 76 50 52" fill="none" stroke="#22c55e" stroke-width="4"/>
<!-- lá -->
<path d="M49 82 Q35 70 26 77 Q36 90 49 84 Z" fill="#22c55e" stroke="#0b1220" stroke-width="2.8"/>
<path d="M51 72 Q65 60 74 67 Q64 80 51 74 Z" fill="#22c55e" stroke="#0b1220" stroke-width="2.8"/>
<!-- cánh hoa -->
<ellipse cx="50" cy="23" rx="9.5" ry="12.5" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="63" cy="30.5" rx="9.5" ry="12.5" transform="rotate(60 63 30.5)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="63" cy="45.5" rx="9.5" ry="12.5" transform="rotate(120 63 45.5)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="50" cy="53" rx="9.5" ry="12.5" transform="rotate(180 50 53)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="37" cy="45.5" rx="9.5" ry="12.5" transform="rotate(240 37 45.5)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="37" cy="30.5" rx="9.5" ry="12.5" transform="rotate(300 37 30.5)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="43" cy="25" rx="3" ry="5" transform="rotate(-20 43 25)" fill="{H}"/>
<!-- nhụy -->
<circle cx="50" cy="38" r="10" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<circle cx="47" cy="35" r="3" fill="#fef08a"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'C' to "#a16207", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'C' to "#facc15", 'D' to "#f9a8d4"), """
<!-- mắt -->
<ellipse cx="45.5" cy="37" rx="2.7" ry="3.4" fill="#0b1220"/>
<circle cx="43.8" cy="34.4" r="2" fill="#ffffff"/>
<circle cx="47" cy="39.8" r="0.9" fill="#ffffff"/>
<ellipse cx="54.5" cy="37" rx="2.7" ry="3.4" fill="#0b1220"/>
<circle cx="52.8" cy="34.4" r="2" fill="#ffffff"/>
<circle cx="56" cy="39.8" r="0.9" fill="#ffffff"/>
<!-- miệng -->
<path d="M47 43 Q50 47 53 43" fill="none" stroke="#0b1220" stroke-width="1.8"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "nam", "cây nấm", listOf("nấm", "cây nấm", "mushroom"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- thân nấm -->
<path d="M37 62 Q34 88 42 93 L58 93 Q66 88 63 62 Z" fill="#fde68a" stroke="#0b1220" stroke-width="3.5"/>
<path d="M56 64 L63 62 Q65 86 58 92 L55 92 Q60 80 56 64 Z" fill="#d6a77a"/>
<!-- mũ nấm -->
<path d="M12 60 Q14 18 50 16 Q86 18 88 60 Q50 70 12 60 Z" fill="{A}"/>
<path d="M88 60 Q86 22 56 16.5 Q78 30 78 62 Z" fill="{S}"/>
<ellipse cx="27" cy="32" rx="7" ry="4" transform="rotate(-40 27 32)" fill="{H}"/>
<path d="M12 60 Q14 18 50 16 Q86 18 88 60 Q50 70 12 60 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- chấm trắng -->
<circle cx="32" cy="39" r="6" fill="#ffffff"/>
<circle cx="55" cy="28" r="7" fill="#ffffff"/>
<circle cx="73" cy="44" r="5" fill="#ffffff"/>
<circle cx="47" cy="52" r="4.5" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4"), """<!-- má hồng -->
<ellipse cx="38.5" cy="82" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="61.5" cy="82" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="45" cy="77" rx="2.7" ry="3.4" fill="#0b1220"/>
<circle cx="43.3" cy="74.4" r="2" fill="#ffffff"/>
<circle cx="46.5" cy="79.8" r="0.9" fill="#ffffff"/>
<ellipse cx="55" cy="77" rx="2.7" ry="3.4" fill="#0b1220"/>
<circle cx="53.3" cy="74.4" r="2" fill="#ffffff"/>
<circle cx="56.5" cy="79.8" r="0.9" fill="#ffffff"/>
<!-- miệng -->
<path d="M47 83 Q50 87 53 83" fill="none" stroke="#0b1220" stroke-width="1.8"/>"""),
                MauVe.Look(mapOf('A' to "#a16207", 'S' to "#78350f", 'H' to "#d6a77a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "nha", "ngôi nhà nhỏ", listOf("nhà", "ngôi nhà", "căn nhà", "nhà ở", "house", "home"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- ống khói -->
<rect x="63" y="16" width="10" height="20" fill="#94a3b8" stroke="#0b1220" stroke-width="3.5"/>
<!-- tường -->
<rect x="22" y="46" width="56" height="47" fill="#fde68a" stroke="#0b1220" stroke-width="3.5"/>
<rect x="66" y="48" width="10" height="43" fill="#d6a77a"/>
<!-- mái -->
<polygon points="11,51 50,13 89,51" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<polygon points="50,13 89,51 78,51 50,24" fill="{S}"/>
<polygon points="11,51 50,13 89,51" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- cửa -->
<rect x="42" y="64" width="16" height="29" rx="3" fill="#a16207" stroke="#0b1220" stroke-width="3"/>
<circle cx="54" cy="79" r="1.8" fill="#facc15"/>
<!-- cửa sổ -->
<rect x="26" y="56" width="12" height="12" rx="1" fill="#38bdf8" stroke="#0b1220" stroke-width="2.6"/>
<line x1="32" y1="56" x2="32" y2="68" stroke="#0b1220" stroke-width="1.6"/>
<line x1="26" y1="62" x2="38" y2="62" stroke="#0b1220" stroke-width="1.6"/>
<rect x="62" y="56" width="12" height="12" rx="1" fill="#38bdf8" stroke="#0b1220" stroke-width="2.6"/>
<line x1="68" y1="56" x2="68" y2="68" stroke="#0b1220" stroke-width="1.6"/>
<line x1="62" y1="62" x2="74" y2="62" stroke="#0b1220" stroke-width="1.6"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "kiem", "thanh kiếm", listOf("kiếm", "thanh kiếm", "gươm", "đao", "sword", "blade"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<g transform="rotate(45 50 50)">
<!-- lưỡi kiếm -->
<polygon points="44,62 44,15 50,4 56,15 56,62" fill="{A}"/>
<polygon points="50,4 56,15 56,62 50,62" fill="{S}"/>
<polygon points="44,60 44,16 47.5,9 47.5,60" fill="{H}"/>
<polygon points="44,62 44,15 50,4 56,15 56,62" fill="none" stroke="#0b1220" stroke-width="3.2"/>
<!-- chuôi -->
<rect x="45" y="70" width="10" height="18" fill="#a16207" stroke="#0b1220" stroke-width="3"/>
<line x1="45" y1="75" x2="55" y2="75" stroke="#78350f" stroke-width="1.8"/>
<line x1="45" y1="81" x2="55" y2="81" stroke="#78350f" stroke-width="1.8"/>
<!-- đốc kiếm -->
<rect x="31" y="62" width="38" height="9" rx="3" fill="{C}" stroke="#0b1220" stroke-width="3"/>
<circle cx="50" cy="66.5" r="3.2" fill="#ef4444" stroke="#0b1220" stroke-width="1.6"/>
<circle cx="50" cy="92" r="5" fill="{C}" stroke="#0b1220" stroke-width="3"/>
</g>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#e5e7eb", 'S' to "#94a3b8", 'H' to "#ffffff", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'C' to "#a16207", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'C' to "#e5e7eb", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "khien", "cái khiên", listOf("khiên", "cái khiên", "tấm khiên", "shield"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- khiên -->
<path d="M50 8 L84 18 Q86 58 50 92 Q14 58 16 18 Z" fill="{A}"/>
<path d="M50 8 L84 18 Q86 58 50 92 Z" fill="{S}"/>
<path d="M50 8 L84 18 Q86 58 50 92 Q14 58 16 18 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<path d="M50 15 L78 23 Q79 55 50 84 Q21 55 22 23 Z" fill="none" stroke="{C}" stroke-width="3.2"/>
<!-- ngôi sao -->
<polygon points="50,32 53.8,41.7 64.3,42.4 56.2,49 58.8,59.1 50,53.5 41.2,59.1 43.8,49 35.7,42.4 46.2,41.7" fill="{C}" stroke="#0b1220" stroke-width="2.6"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#1d4ed8", 'S' to "#1e3a8a", 'H' to "#38bdf8", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'C' to "#facc15", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#e5e7eb", 'S' to "#94a3b8", 'H' to "#ffffff", 'C' to "#ef4444", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "ruong", "rương báu", listOf("rương", "rương báu", "hòm", "hòm báu", "kho báu", "chest", "treasure"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- nắp -->
<path d="M14 46 L14 34 Q14 18 50 18 Q86 18 86 34 L86 46 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<path d="M70 21 Q86 24 86 34 L86 46 L74 46 Z" fill="{S}"/>
<path d="M14 46 L14 34 Q14 18 50 18 Q86 18 86 34 L86 46 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- thân rương -->
<rect x="14" y="46" width="72" height="44" rx="3" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<rect x="72" y="48" width="12" height="40" fill="{S}"/>
<line x1="16" y1="62" x2="84" y2="62" stroke="{S}" stroke-width="2"/>
<line x1="16" y1="76" x2="84" y2="76" stroke="{S}" stroke-width="2"/>
<rect x="14" y="46" width="72" height="44" rx="3" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- đai -->
<rect x="22" y="20" width="9" height="70" fill="#facc15" stroke="#0b1220" stroke-width="2.6"/>
<rect x="69" y="20" width="9" height="70" fill="#facc15" stroke="#0b1220" stroke-width="2.6"/>
<rect x="11" y="43" width="78" height="7" rx="2" fill="#facc15" stroke="#0b1220" stroke-width="2.8"/>
<!-- khóa -->
<rect x="42" y="41" width="16" height="17" rx="2" fill="#facc15" stroke="#0b1220" stroke-width="2.8"/>
<circle cx="50" cy="47.5" r="2.4" fill="#0b1220"/>
<rect x="49" y="48" width="2" height="6" fill="#0b1220"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#a16207", 'S' to "#78350f", 'H' to "#d6a77a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "chia_khoa", "chìa khóa", listOf("chìa khóa", "chìa khoá", "chìa", "key"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<g transform="rotate(-25 50 50)">
<!-- thân chìa -->
<rect x="42" y="45" width="48" height="10" rx="2" fill="{A}" stroke="#0b1220" stroke-width="3.2"/>
<!-- răng chìa -->
<rect x="70" y="54" width="7" height="12" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<rect x="81" y="54" width="7" height="9" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<rect x="42" y="45" width="48" height="10" rx="2" fill="{A}"/>
<line x1="46" y1="48" x2="86" y2="48" stroke="{H}" stroke-width="2"/>
<!-- vòng chìa -->
<path d="M10 50 A18 18 0 1 0 46 50 A18 18 0 1 0 10 50 Z M21 50 A7 7 0 1 1 35 50 A7 7 0 1 1 21 50 Z" fill="{A}" fill-rule="evenodd" stroke="#0b1220" stroke-width="3.5"/>
<path d="M33 37 A14 14 0 0 1 42 50" fill="none" stroke="{S}" stroke-width="3"/>
<path d="M15 44 A12 12 0 0 1 22 36" fill="none" stroke="{H}" stroke-width="3"/>
</g>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#e5e7eb", 'S' to "#94a3b8", 'H' to "#ffffff", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "binh_thuoc", "bình thuốc", listOf("bình máu", "bình thuốc", "lọ thuốc", "thuốc", "bình mana", "potion", "mana"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- bình -->
<path d="M41 20 L41 40 A28 28 0 1 0 59 40 L59 20 Z" fill="#a5f3fc"/>
<!-- nước thuốc -->
<path d="M22.7 58 A28 28 0 1 0 77.3 58 Z" fill="{A}"/>
<path d="M77.3 58 A28 28 0 0 1 50 92 Q70 80 72 58 Z" fill="{S}"/>
<ellipse cx="50" cy="58" rx="27.3" ry="4" fill="{H}"/>
<circle cx="40" cy="72" r="3" fill="#ffffff"/>
<circle cx="56" cy="80" r="2" fill="#ffffff"/>
<circle cx="60" cy="68" r="2.4" fill="#ffffff"/>
<ellipse cx="32" cy="50" rx="3.4" ry="7" transform="rotate(25 32 50)" fill="#ffffff"/>
<path d="M41 20 L41 40 A28 28 0 1 0 59 40 L59 20 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- nút bần -->
<rect x="38" y="10" width="24" height="12" rx="3" fill="#d6a77a" stroke="#0b1220" stroke-width="3"/>
<line x1="44" y1="12" x2="44" y2="20" stroke="#a16207" stroke-width="1.6"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "may", "đám mây", listOf("mây", "đám mây", "cloud"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- mây -->
<circle cx="28" cy="58" r="16.8" fill="#0b1220"/>
<circle cx="48" cy="46" r="21.8" fill="#0b1220"/>
<circle cx="70" cy="52" r="17.8" fill="#0b1220"/>
<circle cx="40" cy="66" r="14.8" fill="#0b1220"/>
<circle cx="62" cy="66" r="14.8" fill="#0b1220"/>
<circle cx="28" cy="58" r="15" fill="{A}"/>
<circle cx="48" cy="46" r="20" fill="{A}"/>
<circle cx="70" cy="52" r="16" fill="{A}"/>
<circle cx="40" cy="66" r="13" fill="{A}"/>
<circle cx="62" cy="66" r="13" fill="{A}"/>
<ellipse cx="60" cy="70" rx="18" ry="5.5" fill="{S}"/>
<circle cx="42" cy="38" r="5" fill="{H}"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'D' to "#f9a8d4"), """<!-- má hồng -->
<ellipse cx="35" cy="61" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="65" cy="61" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="42" cy="55" rx="3.6" ry="4.6" fill="#0b1220"/>
<circle cx="40.3" cy="52.4" r="2" fill="#ffffff"/>
<circle cx="43.5" cy="57.8" r="0.9" fill="#ffffff"/>
<ellipse cx="58" cy="55" rx="3.6" ry="4.6" fill="#0b1220"/>
<circle cx="56.3" cy="52.4" r="2" fill="#ffffff"/>
<circle cx="59.5" cy="57.8" r="0.9" fill="#ffffff"/>
<!-- miệng -->
<path d="M46 61 Q50 65 54 61" fill="none" stroke="#0b1220" stroke-width="1.8"/>"""),
                MauVe.Look(mapOf('A' to "#94a3b8", 'S' to "#475569", 'H' to "#e5e7eb", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "mat_troi", "ông mặt trời", listOf("mặt trời", "ông mặt trời", "sun"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- tia nắng -->
<polygon points="79.6,45.3 96,50 79.6,54.7" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="78,60.8 89.8,73 73.3,68.9" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="68.9,73.3 73,89.8 60.8,78" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="54.7,79.6 50,96 45.3,79.6" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="39.2,78 27,89.8 31.1,73.3" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="26.7,68.9 10.2,73 22,60.8" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="20.4,54.7 4,50 20.4,45.3" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="22,39.2 10.2,27 26.7,31.1" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="31.1,26.7 27,10.2 39.2,22" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="45.3,20.4 50,4 54.7,20.4" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="60.8,22 73,10.2 68.9,26.7" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<polygon points="73.3,31.1 89.8,27 78,39.2" fill="{C}" stroke="#0b1220" stroke-width="2.8"/>
<!-- mặt trời -->
<circle cx="50" cy="50" r="27" fill="{A}"/>
<path d="M76.6 45.3 A27 27 0 0 1 40.8 75.4 A32.4 32.4 0 0 0 76.6 45.3 Z" fill="{S}"/>
<ellipse cx="39" cy="37" rx="6" ry="3.4" transform="rotate(-40 39 37)" fill="{H}"/>
<circle cx="50" cy="50" r="27" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'C' to "#f97316", 'D' to "#f9a8d4"), """<!-- má hồng -->
<ellipse cx="34" cy="55" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="66" cy="55" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="41" cy="49" rx="3.6" ry="4.6" fill="#0b1220"/>
<circle cx="39.3" cy="46.4" r="2" fill="#ffffff"/>
<circle cx="42.5" cy="51.8" r="0.9" fill="#ffffff"/>
<ellipse cx="59" cy="49" rx="3.6" ry="4.6" fill="#0b1220"/>
<circle cx="57.3" cy="46.4" r="2" fill="#ffffff"/>
<circle cx="60.5" cy="51.8" r="0.9" fill="#ffffff"/>
<!-- miệng -->
<path d="M46 55 Q50 59 54 55" fill="none" stroke="#0b1220" stroke-width="1.8"/>"""),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'C' to "#f97316", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "mat_trang", "mặt trăng", listOf("mặt trăng", "trăng", "moon"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- mặt trăng -->
<path d="M62 10 A40 40 0 1 0 90 68 A32 32 0 0 1 62 10 Z" fill="{A}"/>
<path d="M90 68 A40 40 0 0 1 22 76 A36 36 0 0 0 82 70 Z" fill="{S}"/>
<circle cx="30" cy="42" r="5" fill="{S}"/>
<circle cx="44" cy="70" r="4" fill="{S}"/>
<ellipse cx="32" cy="26" rx="6" ry="3.2" transform="rotate(-40 32 26)" fill="{H}"/>
<path d="M62 10 A40 40 0 1 0 90 68 A32 32 0 0 1 62 10 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#fef08a", 'S' to "#facc15", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#fef08a", 'S' to "#facc15", 'H' to "#ffffff", 'D' to "#f9a8d4"), """<!-- mặt ngủ -->
<path d="M32 52 Q36 56 40 52" fill="none" stroke="#0b1220" stroke-width="2"/>
<path d="M48 60 Q52 64 56 60" fill="none" stroke="#0b1220" stroke-width="2"/>
<ellipse cx="36" cy="61" rx="3.6" ry="2.2" fill="#f9a8d4"/>""")
            ),
            mapOf('A' to 0, 'S' to 1, 'H' to 0)
        ),
        MauVe.Mau(
            "kim_cuong", "viên ngọc", listOf("kim cương", "đá quý", "viên ngọc", "ngọc", "pha lê", "gem", "diamond", "crystal", "ruby"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- mặt trên -->
<polygon points="34,18 66,18 58,36 42,36" fill="{H}"/>
<polygon points="20,36 34,18 42,36" fill="{A}"/>
<polygon points="66,18 80,36 58,36" fill="{S}"/>
<!-- mặt dưới -->
<polygon points="20,36 42,36 50,86" fill="{A}"/>
<polygon points="42,36 58,36 50,86" fill="{H}"/>
<polygon points="58,36 80,36 50,86" fill="{S}"/>
<path d="M20 36 L80 36 M42 36 L50 86 M58 36 L50 86 M34 18 L42 36 M66 18 L58 36" fill="none" stroke="#0b1220" stroke-width="1.6"/>
<polygon points="20,36 34,18 66,18 80,36 50,86" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- lấp lánh -->
<polygon points="30,22 31.1,26.9 36,28 31.1,29.1 30,34 28.9,29.1 24,28 28.9,26.9" fill="#ffffff"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "vuong_mien", "vương miện", listOf("vương miện", "crown"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- vương miện -->
<polygon points="16,66 13,28 32,48 50,20 68,48 87,28 84,66" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<polygon points="50,20 68,48 87,28 84,66 70,66" fill="{S}"/>
<polygon points="16,66 13,28 32,48 50,20 68,48 87,28 84,66" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="13" cy="26" r="4.5" fill="{A}" stroke="#0b1220" stroke-width="2.6"/>
<circle cx="50" cy="18" r="5" fill="{A}" stroke="#0b1220" stroke-width="2.6"/>
<circle cx="87" cy="26" r="4.5" fill="{A}" stroke="#0b1220" stroke-width="2.6"/>
<!-- đai -->
<rect x="14" y="62" width="72" height="16" rx="3" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<rect x="16" y="64" width="68" height="4" fill="{H}"/>
<!-- ngọc -->
<circle cx="31" cy="70" r="4.5" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<circle cx="50" cy="70" r="5" fill="#38bdf8" stroke="#0b1220" stroke-width="2"/>
<circle cx="69" cy="70" r="4.5" fill="#22c55e" stroke="#0b1220" stroke-width="2"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#e5e7eb", 'S' to "#94a3b8", 'H' to "#ffffff", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "lua", "ngọn lửa", listOf("lửa", "ngọn lửa", "đám cháy", "fire", "flame"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- lửa ngoài -->
<path d="M50 5 C60 24 82 34 81 60 C80 81 66 95 50 95 C34 95 19 81 19 61 C19 46 29 38 32 25 C38 35 41 41 44 45 C44 30 46 18 50 5 Z" fill="{C}"/>
<!-- lửa giữa -->
<path d="M50 32 C58 46 70 54 69 69 C68 82 60 89 50 89 C40 89 31 82 31 70 C31 61 37 55 39 47 C43 54 45 57 47 59 C47 50 48 42 50 32 Z" fill="{A}"/>
<!-- lõi -->
<path d="M50 58 C55 66 60 70 59 77 C58 83 54 85 50 85 C46 85 42 83 42 77 C42 72 46 68 50 58 Z" fill="{H}"/>
<path d="M50 5 C60 24 82 34 81 60 C80 81 66 95 50 95 C34 95 19 81 19 61 C19 46 29 38 32 25 C38 35 41 41 44 45 C44 30 46 18 50 5 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'C' to "#f97316", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'C' to "#1d4ed8", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'C' to "#1e3a8a", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'C' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "xe", "chiếc ô tô", listOf("ô tô", "xe hơi", "xe ô tô", "xe con", "xe đua", "xe", "car", "oto"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- nóc xe -->
<path d="M23 53 L32 32 Q34 28 40 28 L62 28 Q66 28 69 32 L79 53 Z" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- cửa kính -->
<polygon points="30,51 36,34 48,34 48,51" fill="#a5f3fc" stroke="#0b1220" stroke-width="2.6"/>
<polygon points="52,34 64,34 71,51 52,51" fill="#a5f3fc" stroke="#0b1220" stroke-width="2.6"/>
<!-- thân xe -->
<path d="M7 66 Q7 53 18 52 L82 52 Q93 53 93 66 L93 74 Q93 79 88 79 L12 79 Q7 79 7 74 Z" fill="{A}"/>
<rect x="9" y="70" width="82" height="7" fill="{S}"/>
<line x1="12" y1="58" x2="86" y2="58" stroke="{H}" stroke-width="2.6"/>
<path d="M7 66 Q7 53 18 52 L82 52 Q93 53 93 66 L93 74 Q93 79 88 79 L12 79 Q7 79 7 74 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- đèn -->
<ellipse cx="89" cy="62" rx="2.6" ry="3.8" fill="#facc15" stroke="#0b1220" stroke-width="1.6"/>
<rect x="8" y="60" width="4" height="6" fill="#ef4444" stroke="#0b1220" stroke-width="1.4"/>
<!-- bánh xe -->
<circle cx="28" cy="79" r="11" fill="#1f2937" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="28" cy="79" r="4.5" fill="#94a3b8" stroke="#0b1220" stroke-width="2"/>
<circle cx="72" cy="79" r="11" fill="#1f2937" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="72" cy="79" r="4.5" fill="#94a3b8" stroke="#0b1220" stroke-width="2"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0), weak = true
        ),
        MauVe.Mau(
            "bui_cay", "bụi cây", listOf("bụi cây", "bụi cỏ", "bụi rậm", "bụi", "bush"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- bụi cây -->
<circle cx="25" cy="66" r="16.8" fill="#0b1220"/>
<circle cx="43" cy="55" r="20.8" fill="#0b1220"/>
<circle cx="63" cy="56" r="19.8" fill="#0b1220"/>
<circle cx="78" cy="69" r="14.8" fill="#0b1220"/>
<circle cx="50" cy="72" r="18.8" fill="#0b1220"/>
<circle cx="25" cy="66" r="15" fill="{A}"/>
<circle cx="43" cy="55" r="19" fill="{A}"/>
<circle cx="63" cy="56" r="18" fill="{A}"/>
<circle cx="78" cy="69" r="13" fill="{A}"/>
<circle cx="50" cy="72" r="17" fill="{A}"/>
<ellipse cx="58" cy="80" rx="22" ry="6" fill="{S}"/>
<circle cx="38" cy="48" r="5" fill="{H}"/>
<circle cx="62" cy="49" r="4" fill="{H}"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'D' to "#f9a8d4"), """<!-- quả mọng -->
<circle cx="34" cy="62" r="3.6" fill="#ef4444" stroke="#0b1220" stroke-width="1.8"/>
<circle cx="52" cy="58" r="3.6" fill="#ef4444" stroke="#0b1220" stroke-width="1.8"/>
<circle cx="66" cy="66" r="3.6" fill="#ef4444" stroke="#0b1220" stroke-width="1.8"/>
<circle cx="44" cy="74" r="3.6" fill="#ef4444" stroke="#0b1220" stroke-width="1.8"/>
<circle cx="74" cy="60" r="3.6" fill="#ef4444" stroke="#0b1220" stroke-width="1.8"/>""")
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "ca_rot", "củ cà rốt", listOf("cà rốt", "củ cà rốt", "carrot"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- lá -->
<path d="M46 26 Q34 10 38 4 Q46 12 50 24 Z" fill="#22c55e" stroke="#0b1220" stroke-width="2.6"/>
<path d="M50 24 Q50 6 56 2 Q60 14 54 26 Z" fill="#15803d" stroke="#0b1220" stroke-width="2.6"/>
<path d="M54 26 Q64 12 70 14 Q66 24 56 30 Z" fill="#22c55e" stroke="#0b1220" stroke-width="2.6"/>
<!-- củ -->
<path d="M36 30 Q50 22 64 30 Q66 40 52 94 Q48 96 47 92 Q34 40 36 30 Z" fill="{A}"/>
<path d="M64 30 Q66 40 52 94 Q56 60 56 30 Z" fill="{S}"/>
<line x1="42" y1="44" x2="48" y2="44" stroke="{S}" stroke-width="2"/>
<line x1="52" y1="58" x2="57" y2="58" stroke="{S}" stroke-width="2"/>
<line x1="45" y1="70" x2="50" y2="70" stroke="{S}" stroke-width="2"/>
<path d="M36 30 Q50 22 64 30 Q66 40 52 94 Q48 96 47 92 Q34 40 36 30 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#f97316", 'S' to "#c2410c", 'H' to "#fdba74", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "dau_tay", "quả dâu tây", listOf("dâu tây", "quả dâu", "dâu", "strawberry"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- quả dâu -->
<path d="M50 92 C34 84 18 64 20 44 C22 30 36 26 50 32 C64 26 78 30 80 44 C82 64 66 84 50 92 Z" fill="{A}"/>
<path d="M80 44 C82 64 66 84 50 92 C62 78 72 62 70 44 Z" fill="{S}"/>
<ellipse cx="32" cy="42" rx="4" ry="6" transform="rotate(30 32 42)" fill="{H}"/>
<!-- hạt -->
<ellipse cx="34" cy="46" rx="1.4" ry="2.2" fill="#fef08a"/>
<ellipse cx="50" cy="44" rx="1.4" ry="2.2" fill="#fef08a"/>
<ellipse cx="66" cy="46" rx="1.4" ry="2.2" fill="#fef08a"/>
<ellipse cx="40" cy="58" rx="1.4" ry="2.2" fill="#fef08a"/>
<ellipse cx="58" cy="58" rx="1.4" ry="2.2" fill="#fef08a"/>
<ellipse cx="48" cy="70" rx="1.4" ry="2.2" fill="#fef08a"/>
<ellipse cx="34" cy="66" rx="1.4" ry="2.2" fill="#fef08a"/>
<ellipse cx="64" cy="68" rx="1.4" ry="2.2" fill="#fef08a"/>
<ellipse cx="50" cy="82" rx="1.4" ry="2.2" fill="#fef08a"/>
<path d="M50 92 C34 84 18 64 20 44 C22 30 36 26 50 32 C64 26 78 30 80 44 C82 64 66 84 50 92 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- lá -->
<polygon points="50,14 53.5,25.1 65.2,25.1 55.7,31.9 59.4,42.9 50,36 40.6,42.9 44.3,31.9 34.8,25.1 46.5,25.1" fill="#22c55e" stroke="#0b1220" stroke-width="2.6"/>
<path d="M50 22 Q52 12 56 8" fill="none" stroke="#0b1220" stroke-width="5.6"/>
<path d="M50 22 Q52 12 56 8" fill="none" stroke="#15803d" stroke-width="2.4"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "slime", "quái slime", listOf("slime", "quái vật", "con quái", "quái", "monster"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- slime -->
<path d="M14 86 Q8 62 24 46 Q36 28 50 27 Q64 28 76 46 Q92 62 86 86 Q50 94 14 86 Z" fill="{A}"/>
<path d="M86 86 Q92 62 76 46 Q84 64 78 84 Q50 92 20 87 Q50 94 86 86 Z" fill="{S}"/>
<ellipse cx="34" cy="46" rx="7" ry="4" transform="rotate(-40 34 46)" fill="{H}"/>
<circle cx="27" cy="58" r="2.4" fill="{H}"/>
<path d="M14 86 Q8 62 24 46 Q36 28 50 27 Q64 28 76 46 Q92 62 86 86 Q50 94 14 86 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- má hồng -->
<ellipse cx="33" cy="70" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="67" cy="70" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="40" cy="62" rx="6.4" ry="7.8" fill="{K}"/>
<ellipse cx="40" cy="62" rx="4.6" ry="6" fill="#0b1220"/>
<circle cx="38.3" cy="59.4" r="2" fill="#ffffff"/>
<circle cx="41.5" cy="64.8" r="0.9" fill="#ffffff"/>
<ellipse cx="60" cy="62" rx="6.4" ry="7.8" fill="{K}"/>
<ellipse cx="60" cy="62" rx="4.6" ry="6" fill="#0b1220"/>
<circle cx="58.3" cy="59.4" r="2" fill="#ffffff"/>
<circle cx="61.5" cy="64.8" r="0.9" fill="#ffffff"/>
<!-- miệng -->
<path d="M45 72 Q50 77 55 72" fill="none" stroke="#0b1220" stroke-width="2"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#22c55e", 'S' to "#15803d", 'H' to "#86efac", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#8b5cf6", 'S' to "#1e3a8a", 'H' to "#f9a8d4", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "ma", "con ma", listOf("con ma", "hồn ma", "bóng ma", "ma", "ghost"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- tay -->
<ellipse cx="15" cy="56" rx="5.5" ry="9" transform="rotate(40 15 56)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<ellipse cx="85" cy="56" rx="5.5" ry="9" transform="rotate(-40 85 56)" fill="{A}" stroke="#0b1220" stroke-width="3"/>
<!-- con ma -->
<path d="M20 90 L20 44 Q20 12 50 12 Q80 12 80 44 L80 90 L70 82 L60 90 L50 82 L40 90 L30 82 Z" fill="{A}"/>
<path d="M80 44 L80 90 L70 82 L66 85 Q72 66 66 22 Q80 30 80 44 Z" fill="{S}"/>
<ellipse cx="33" cy="28" rx="6" ry="3.4" transform="rotate(-40 33 28)" fill="{H}"/>
<path d="M20 90 L20 44 Q20 12 50 12 Q80 12 80 44 L80 90 L70 82 L60 90 L50 82 L40 90 L30 82 Z" fill="none" stroke="#0b1220" stroke-width="3.5"/>
<!-- má hồng -->
<ellipse cx="35" cy="54" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="65" cy="54" rx="4.8" ry="3" fill="{D}"/>
<!-- mắt -->
<ellipse cx="40.5" cy="45" rx="4.4" ry="6" fill="#0b1220"/>
<circle cx="38.8" cy="42.4" r="2" fill="#ffffff"/>
<circle cx="42" cy="47.8" r="0.9" fill="#ffffff"/>
<ellipse cx="59.5" cy="45" rx="4.4" ry="6" fill="#0b1220"/>
<circle cx="57.8" cy="42.4" r="2" fill="#ffffff"/>
<circle cx="61" cy="47.8" r="0.9" fill="#ffffff"/>
<!-- miệng -->
<ellipse cx="50" cy="58" rx="3.4" ry="4.2" fill="#0b1220"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#a5f3fc", 'S' to "#38bdf8", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#f9a8d4", 'S' to "#f472b6", 'H' to "#ffffff", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "robot", "chú robot", listOf("robot", "rô bốt", "rôbốt", "người máy"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- ăng-ten -->
<line x1="50" y1="18" x2="50" y2="9" stroke="#0b1220" stroke-width="2.6"/>
<circle cx="50" cy="7" r="4" fill="#ef4444" stroke="#0b1220" stroke-width="2"/>
<!-- tai -->
<rect x="21" y="27" width="8" height="14" rx="2" fill="{S}" stroke="#0b1220" stroke-width="2.8"/>
<rect x="71" y="27" width="8" height="14" rx="2" fill="{S}" stroke="#0b1220" stroke-width="2.8"/>
<!-- tay -->
<rect x="17" y="54" width="11" height="24" rx="4" fill="{S}" stroke="#0b1220" stroke-width="3"/>
<rect x="72" y="54" width="11" height="24" rx="4" fill="{S}" stroke="#0b1220" stroke-width="3"/>
<!-- chân -->
<rect x="36" y="80" width="11" height="14" rx="2" fill="{S}" stroke="#0b1220" stroke-width="3"/>
<rect x="53" y="80" width="11" height="14" rx="2" fill="{S}" stroke="#0b1220" stroke-width="3"/>
<!-- thân -->
<rect x="29" y="51" width="42" height="32" rx="5" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<rect x="39" y="58" width="22" height="15" rx="2" fill="#1f2937" stroke="#0b1220" stroke-width="2"/>
<circle cx="44" cy="65.5" r="2.6" fill="#ef4444"/>
<circle cx="50" cy="65.5" r="2.6" fill="#facc15"/>
<circle cx="56" cy="65.5" r="2.6" fill="#22c55e"/>
<!-- đầu -->
<rect x="27" y="17" width="46" height="34" rx="7" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<rect x="31" y="20" width="12" height="4" rx="2" fill="{H}"/>
<!-- mắt -->
<circle cx="40" cy="32" r="6.5" fill="#38bdf8" stroke="#0b1220" stroke-width="2.6"/>
<circle cx="60" cy="32" r="6.5" fill="#38bdf8" stroke="#0b1220" stroke-width="2.6"/>
<circle cx="38.4" cy="30.2" r="2" fill="#ffffff"/>
<circle cx="58.4" cy="30.2" r="2" fill="#ffffff"/>
<!-- miệng -->
<rect x="40" y="41" width="20" height="5" rx="1.5" fill="#ffffff" stroke="#0b1220" stroke-width="2"/>
<line x1="45" y1="41" x2="45" y2="46" stroke="#0b1220" stroke-width="1.4"/>
<line x1="50" y1="41" x2="50" y2="46" stroke="#0b1220" stroke-width="1.4"/>
<line x1="55" y1="41" x2="55" y2="46" stroke="#0b1220" stroke-width="1.4"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#e5e7eb", 'S' to "#94a3b8", 'H' to "#ffffff", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#38bdf8", 'S' to "#1d4ed8", 'H' to "#a5f3fc", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#facc15", 'S' to "#f97316", 'H' to "#fef08a", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ef4444", 'S' to "#b91c1c", 'H' to "#fca5a5", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2, 'H' to 0)
        ),
        MauVe.Mau(
            "nguoi_tuyet", "người tuyết", listOf("người tuyết", "snowman"),
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg">
<!-- thân dưới -->
<circle cx="50" cy="74" r="22" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<circle cx="43" cy="66" r="3" fill="{S}"/>
<!-- đầu -->
<circle cx="50" cy="36" r="17" fill="{A}" stroke="#0b1220" stroke-width="3.5"/>
<!-- mũ -->
<rect x="34" y="6" width="32" height="18" rx="2" fill="#1f2937" stroke="#0b1220" stroke-width="3"/>
<rect x="28" y="21" width="44" height="6" rx="2" fill="#1f2937" stroke="#0b1220" stroke-width="3"/>
<rect x="34" y="16" width="32" height="4" fill="{C}"/>
<!-- khăn quàng -->
<path d="M34 50 Q50 58 66 50" fill="none" stroke="#0b1220" stroke-width="10.8"/>
<path d="M34 50 Q50 58 66 50" fill="none" stroke="{C}" stroke-width="6"/>
<path d="M60 54 L66 70 L58 70 L55 56 Z" fill="{C}" stroke="#0b1220" stroke-width="2.4"/>
<!-- nút áo -->
<circle cx="50" cy="68" r="2.8" fill="#0b1220"/>
<circle cx="50" cy="78" r="2.8" fill="#0b1220"/>
<!-- tay -->
<path d="M30 66 L14 54 M20 58 L16 50" fill="none" stroke="#78350f" stroke-width="2.6"/>
<path d="M70 66 L86 54 M80 58 L84 50" fill="none" stroke="#78350f" stroke-width="2.6"/>
<!-- mắt -->
<ellipse cx="44" cy="34" rx="2.8" ry="3.6" fill="#0b1220"/>
<circle cx="42.3" cy="31.4" r="2" fill="#ffffff"/>
<circle cx="45.5" cy="36.8" r="0.9" fill="#ffffff"/>
<ellipse cx="56" cy="34" rx="2.8" ry="3.6" fill="#0b1220"/>
<circle cx="54.3" cy="31.4" r="2" fill="#ffffff"/>
<circle cx="57.5" cy="36.8" r="0.9" fill="#ffffff"/>
<!-- mũi cà rốt -->
<polygon points="48,38 48,43 60,41" fill="#f97316" stroke="#0b1220" stroke-width="1.6"/>
<!-- má hồng -->
<ellipse cx="40" cy="42" rx="4.8" ry="3" fill="{D}"/>
<ellipse cx="60" cy="42" rx="4.8" ry="3" fill="{D}"/>
<!--x-->
</svg>""",
            listOf(
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'C' to "#ef4444", 'D' to "#f9a8d4")),
                MauVe.Look(mapOf('A' to "#ffffff", 'S' to "#e5e7eb", 'H' to "#ffffff", 'C' to "#38bdf8", 'D' to "#f9a8d4"))
            ),
            mapOf('A' to 1, 'S' to 2)
        ),
    )
}
