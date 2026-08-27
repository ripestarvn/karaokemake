package com.example.ui.util

/**
 * Advanced Japanese & Romaji Bidirectional Converter for Karaoke Studio.
 * Supports:
 * 1. Romaji -> Hiragana & Katakana (with sokuon っ/ッ, digraphs kya/shu/cho, long vowels)
 * 2. Hiragana & Katakana -> Romaji (with syllable hyphenation e.g. "また" -> "Ma-ta")
 * 3. Kanji & Kana (Japanese lyrics) -> Hyphenated Romaji (e.g. "また、心は傷ついた" -> "Ma-ta, ko-ko-ro wa ki-zu-tsu-i-ta")
 */
object RomajiConverter {

    private val ROMAJI_TO_HIRAGANA_MAP = linkedMapOf(
        // Three-letter combinations (digraphs + long sounds)
        "kya" to "きゃ", "kyu" to "きゅ", "kyo" to "きょ",
        "sha" to "しゃ", "shu" to "しゅ", "sho" to "しょ", "shi" to "し",
        "cha" to "ちゃ", "chu" to "ちゅ", "cho" to "ちょ", "chi" to "ち",
        "tsu" to "つ",
        "nya" to "にゃ", "nyu" to "にゅ", "nyo" to "にょ",
        "hya" to "ひゃ", "hyu" to "ひゅ", "hyo" to "ひょ",
        "mya" to "みゃ", "myu" to "みゅ", "myo" to "みょ",
        "rya" to "りゃ", "ryu" to "りゅ", "ryo" to "りょ",
        "gya" to "ぎゃ", "gyu" to "ぎゅ", "gyo" to "ぎょ",
        "ja" to "じゃ", "ju" to "じゅ", "jo" to "じょ", "ji" to "じ",
        "bya" to "びゃ", "byu" to "びゅ", "byo" to "びょ",
        "pya" to "ぴゃ", "pyu" to "ぴゅ", "pyo" to "ぴょ",

        // Two-letter combinations
        "ka" to "か", "ki" to "き", "ku" to "く", "ke" to "け", "ko" to "こ",
        "sa" to "さ", "si" to "し", "su" to "す", "se" to "せ", "so" to "そ",
        "ta" to "た", "ti" to "ち", "tu" to "つ", "te" to "て", "to" to "と",
        "na" to "な", "ni" to "に", "nu" to "ぬ", "ne" to "ね", "no" to "の",
        "ha" to "は", "hi" to "ひ", "fu" to "ふ", "hu" to "ふ", "he" to "へ", "ho" to "ほ",
        "ma" to "ま", "mi" to "み", "mu" to "む", "me" to "め", "mo" to "も",
        "ya" to "や", "yu" to "ゆ", "yo" to "よ",
        "ra" to "ら", "ri" to "り", "ru" to "る", "re" to "れ", "ro" to "ろ",
        "wa" to "わ", "wo" to "を",
        "ga" to "が", "gi" to "ぎ", "gu" to "ぐ", "ge" to "げ", "go" to "ご",
        "za" to "ざ", "zi" to "じ", "zu" to "ず", "ze" to "ぜ", "zo" to "ぞ",
        "da" to "だ", "di" to "ぢ", "du" to "づ", "de" to "で", "do" to "ど",
        "ba" to "ば", "bi" to "び", "bu" to "ぶ", "be" to "べ", "bo" to "ぼ",
        "pa" to "ぱ", "pi" to "ぴ", "pu" to "ぷ", "pe" to "ぺ", "po" to "ぽ",
        "nn" to "ん",

        // Single vowels and 'n'
        "a" to "あ", "i" to "い", "u" to "う", "e" to "え", "o" to "お",
        "n" to "ん"
    )

    private val ROMAJI_TO_KATAKANA_MAP = linkedMapOf(
        // Three-letter combinations
        "kya" to "キャ", "kyu" to "キュ", "kyo" to "キョ",
        "sha" to "シャ", "shu" to "シュ", "sho" to "ショ", "shi" to "シ",
        "cha" to "チャ", "chu" to "チュ", "cho" to "チョ", "chi" to "チ",
        "tsu" to "ツ",
        "nya" to "ニャ", "nyu" to "ニュ", "nyo" to "ニョ",
        "hya" to "ヒャ", "hyu" to "ヒュ", "hyo" to "ヒョ",
        "mya" to "ミャ", "myu" to "ミュ", "myo" to "ミョ",
        "rya" to "リャ", "ryu" to "リュ", "ryo" to "リョ",
        "gya" to "ギャ", "gyu" to "ギュ", "gyo" to "ギョ",
        "ja" to "ジャ", "ju" to "ジュ", "jo" to "ジョ", "ji" to "ジ",
        "bya" to "ビャ", "byu" to "ビュ", "byo" to "ビョ",
        "pya" to "ピャ", "pyu" to "ピュ", "pyo" to "ピョ",

        // Two-letter combinations
        "ka" to "カ", "ki" to "キ", "ku" to "ク", "ke" to "ケ", "ko" to "コ",
        "sa" to "サ", "si" to "シ", "su" to "ス", "se" to "セ", "so" to "ソ",
        "ta" to "タ", "ti" to "チ", "tu" to "ツ", "te" to "テ", "to" to "ト",
        "na" to "ナ", "ni" to "ニ", "nu" to "ヌ", "ne" to "ネ", "no" to "ノ",
        "ha" to "ハ", "hi" to "ヒ", "fu" to "フ", "hu" to "フ", "he" to "ヘ", "ho" to "ホ",
        "ma" to "マ", "mi" to "ミ", "mu" to "ム", "me" to "メ", "mo" to "モ",
        "ya" to "ヤ", "yu" to "ユ", "yo" to "ヨ",
        "ra" to "ラ", "ri" to "リ", "ru" to "ル", "re" to "レ", "ro" to "ロ",
        "wa" to "ワ", "wo" to "ヲ",
        "ga" to "ガ", "gi" to "ギ", "gu" to "グ", "ge" to "ゲ", "go" to "ゴ",
        "za" to "ザ", "zi" to "ジ", "zu" to "ズ", "ze" to "ゼ", "zo" to "ゾ",
        "da" to "ダ", "di" to "ヂ", "du" to "ヅ", "de" to "デ", "do" to "ド",
        "ba" to "バ", "bi" to "ビ", "bu" to "ブ", "be" to "ベ", "bo" to "ボ",
        "pa" to "パ", "pi" to "ピ", "pu" to "プ", "pe" to "ペ", "po" to "ポ",
        "nn" to "ン",

        // Single vowels and 'n'
        "a" to "ア", "i" to "イ", "u" to "ウ", "e" to "エ", "o" to "オ",
        "n" to "ン"
    )

    // Reverse Mapping: Kana to Romaji
    private val KANA_TO_ROMAJI_MAP = linkedMapOf(
        // Hiragana multi-char
        "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
        "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
        "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
        "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
        "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
        "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
        "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
        "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
        "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
        "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
        "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
        "ふぁ" to "fa", "ふぃ" to "fi", "ふぇ" to "fe", "ふぉ" to "fo",
        "てぃ" to "ti", "でぃ" to "di", "とう" to "to-u",

        // Katakana multi-char
        "キャ" to "kya", "キュ" to "kyu", "キョ" to "kyo",
        "シャ" to "sha", "シュ" to "shu", "ショ" to "sho",
        "チャ" to "cha", "チュ" to "chu", "チョ" to "cho",
        "ニャ" to "nya", "ニュ" to "nyu", "ニョ" to "nyo",
        "ヒャ" to "hya", "ヒュ" to "hyu", "ヒョ" to "hyo",
        "ミャ" to "mya", "ミュ" to "myu", "ミョ" to "myo",
        "リャ" to "rya", "リュ" to "ryu", "リョ" to "ryo",
        "ギャ" to "gya", "ギュ" to "gyu", "ギョ" to "gyo",
        "ジャ" to "ja", "ジュ" to "ju", "ジョ" to "jo",
        "ビャ" to "bya", "ビュ" to "byu", "ビョ" to "byo",
        "ピャ" to "pya", "ピュ" to "pyu", "ピョ" to "pyo",
        "ファ" to "fa", "フィ" to "fi", "フェ" to "fe", "フォ" to "fo",
        "ティ" to "ti", "ディ" to "di", "トゥ" to "tu", "ドゥ" to "du",
        "ウィ" to "wi", "ウェ" to "we", "ウォ" to "wo", "ヴァ" to "va", "ヴィ" to "vi", "ヴ" to "vu",

        // Hiragana single char
        "あ" to "a", "い" to "i", "う" to "u", "え" to "e", "お" to "o",
        "か" to "ka", "き" to "ki", "く" to "ku", "け" to "ke", "こ" to "ko",
        "さ" to "sa", "し" to "shi", "す" to "su", "せ" to "se", "そ" to "so",
        "た" to "ta", "ち" to "chi", "つ" to "tsu", "て" to "te", "と" to "to",
        "な" to "na", "に" to "ni", "ぬ" to "nu", "ね" to "ne", "の" to "no",
        "は" to "ha", "ひ" to "hi", "ふ" to "fu", "へ" to "he", "ほ" to "ho",
        "ま" to "ma", "み" to "mi", "む" to "mu", "め" to "me", "mo" to "mo", "も" to "mo",
        "や" to "ya", "ゆ" to "yu", "よ" to "yo",
        "ら" to "ra", "り" to "ri", "る" to "ru", "れ" to "re", "ろ" to "ro",
        "わ" to "wa", "を" to "o", "ん" to "n",
        "が" to "ga", "ぎ" to "gi", "ぐ" to "gu", "げ" to "ge", "ご" to "go",
        "ざ" to "za", "じ" to "ji", "ず" to "zu", "ぜ" to "ze", "ぞ" to "zo",
        "だ" to "da", "ぢ" to "ji", "づ" to "zu", "で" to "de", "ど" to "do",
        "ば" to "ba", "び" to "bi", "ぶ" to "bu", "べ" to "be", "ぼ" to "bo",
        "ぱ" to "pa", "ぴ" to "pi", "ぷ" to "pu", "ぺ" to "pe", "ぽ" to "po",
        "ぁ" to "a", "ぃ" to "i", "ぅ" to "u", "ぇ" to "e", "ぉ" to "o",

        // Katakana single char
        "ア" to "a", "イ" to "i", "ウ" to "u", "エ" to "e", "オ" to "o",
        "カ" to "ka", "キ" to "ki", "ク" to "ku", "ケ" to "ke", "コ" to "ko",
        "サ" to "sa", "シ" to "shi", "ス" to "su", "セ" to "se", "ソ" to "so",
        "タ" to "ta", "チ" to "chi", "ツ" to "tsu", "テ" to "te", "ト" to "to",
        "ナ" to "na", "ニ" to "ni", "ヌ" to "nu", "ネ" to "ne", "ノ" to "no",
        "ハ" to "ha", "ヒ" to "hi", "フ" to "fu", "ヘ" to "he", "ホ" to "ho",
        "マ" to "ma", "ミ" to "mi", "ム" to "mu", "メ" to "me", "モ" to "mo",
        "ヤ" to "ya", "ユ" to "yu", "ヨ" to "yo",
        "ラ" to "ra", "リ" to "ri", "ル" to "ru", "レ" to "re", "ロ" to "ro",
        "ワ" to "wa", "ヲ" to "o", "ン" to "n",
        "ガ" to "ga", "ギ" to "gi", "グ" to "gu", "ゲ" to "ge", "ゴ" to "go",
        "ザ" to "za", "ジ" to "ji", "ズ" to "zu", "ゼ" to "ze", "ゾ" to "zo",
        "ダ" to "da", "ヂ" to "ji", "ヅ" to "zu", "デ" to "de", "ド" to "do",
        "バ" to "ba", "ビ" to "bi", "ブ" to "bu", "ベ" to "be", "ボ" to "bo",
        "パ" to "pa", "ピ" to "pi", "プ" to "pu", "ペ" to "pe", "ポ" to "po",
        "ァ" to "a", "ィ" to "i", "ゥ" to "u", "ェ" to "e", "ォ" to "o",
        "ー" to "-"
    )

    // High-frequency Japanese lyrics Kanji dictionary with syllable-separated Romaji
    private val KANJI_DICTIONARY = linkedMapOf(
        // Words from user prompt & example:
        "傷ついた" to "ki-zu-tsu-i-ta",
        "傷つく" to "ki-zu-tsu-ku",
        "傷つけ" to "ki-zu-tsu-ke",
        "苦しんでいる" to "ku-ru-shin-de i-ru",
        "苦しんで" to "ku-ru-shin-de",
        "苦しみ" to "ku-ru-shi-mi",
        "苦しい" to "ku-ru-shi-i",
        "痛みに" to "i-ta-mi ni",
        "痛み" to "i-ta-mi",
        "痛い" to "i-ta-i",
        "痛む" to "i-ta-mu",
        "心" to "ko-ko-ro",
        "傷" to "ki-zu",
        "苦" to "ku",
        "痛" to "i-ta",

        // Common J-Pop, Anime & Japanese ballad vocabulary
        "愛してる" to "a-i-shi-te-ru",
        "愛した" to "a-i-shi-ta",
        "愛しい" to "i-to-shi-i",
        "愛情" to "a-i-jou",
        "愛" to "a-i",
        "夢見て" to "yu-me-mi-te",
        "夢見る" to "yu-me-mi-ru",
        "夢" to "yu-me",
        "涙" to "na-mi-da",
        "歌う" to "u-ta-u",
        "歌って" to "u-ta-tte",
        "歌" to "u-ta",
        "恋人" to "ko-i-bi-to",
        "恋" to "ko-i",
        "時間" to "ji-kan",
        "時" to "to-ki",
        "世界" to "se-ka-i",
        "未来" to "mi-ra-i",
        "過去" to "ka-ko",
        "現在" to "gen-za-i",
        "永遠" to "e-i-en",
        "奇跡" to "ki-se-ki",
        "運命" to "un-me-i",
        "約束" to "ya-ku-so-ku",
        "記憶" to "ki-o-ku",
        "笑顔" to "e-ga-o",
        "微笑み" to "ho-ho-e-mi",
        "瞳" to "hi-to-mi",
        "言葉" to "ko-to-ba",
        "声" to "ko-e",
        "光" to "hi-ka-ri",
        "影" to "ka-ge",
        "闇" to "ya-mi",
        "夜空" to "yo-zo-ra",
        "夜" to "yo-ru",
        "朝" to "a-sa",
        "夕暮れ" to "yu-u-gu-re",
        "今日" to "kyo-u",
        "明日" to "a-shi-ta",
        "昨日" to "ki-no-u",
        "今" to "i-ma",
        "私" to "wa-ta-shi",
        "僕ら" to "bo-ku-ra",
        "僕" to "bo-ku",
        "君たち" to "ki-mi-ta-chi",
        "君" to "ki-mi",
        "彼" to "ka-re",
        "彼女" to "ka-no-jo",
        "自分" to "ji-bun",
        "誰か" to "da-re-ka",
        "誰" to "da-re",
        "空" to "so-ra",
        "青空" to "a-o-zo-ra",
        "風" to "ka-ze",
        "雨" to "a-me",
        "雪" to "yu-ki",
        "花" to "ha-na",
        "桜" to "sa-ku-ra",
        "月" to "tsu-ki",
        "太陽" to "ta-i-yo-u",
        "星" to "ho-shi",
        "宇宙" to "u-chu-u",
        "海" to "u-mi",
        "波" to "na-mi",
        "道" to "mi-chi",
        "旅" to "ta-bi",
        "手" to "te",
        "足" to "a-shi",
        "胸" to "mu-ne",
        "想い" to "o-mo-i",
        "思い" to "o-mo-i",
        "思う" to "o-mo-u",
        "思って" to "o-mo-tte",
        "忘れない" to "wa-su-re-na-i",
        "忘れて" to "wa-su-re-te",
        "忘れる" to "wa-su-re-ru",
        "覚えている" to "o-bo-e-te i-ru",
        "覚えて" to "o-bo-e-te",
        "会いたい" to "a-i-ta-i",
        "会って" to "a-tte",
        "会う" to "a-u",
        "逢いたい" to "a-i-ta-i",
        "逢う" to "a-u",
        "見上げて" to "mi-a-ge-te",
        "見つめて" to "mi-tsu-me-te",
        "見て" to "mi-te",
        "見る" to "mi-ru",
        "聞かせて" to "ki-ka-se-te",
        "聞いて" to "ki-i-te",
        "聞く" to "ki-ku",
        "叫んで" to "sa-kyn-de",
        "叫ぶ" to "sa-ke-bu",
        "泣かないで" to "na-ka-na-i-de",
        "泣いて" to "na-i-te",
        "泣く" to "na-ku",
        "笑って" to "wa-ra-tte",
        "笑う" to "wa-ra-u",
        "生きて" to "i-ki-te",
        "生きる" to "i-ki-ru",
        "消えて" to "ki-e-te",
        "消える" to "ki-e-ru",
        "届け" to "to-do-ke",
        "届く" to "to-do-ku",
        "響け" to "hi-bi-ke",
        "響く" to "hi-bi-ku",
        "揺れて" to "yu-re-te",
        "揺れる" to "yu-re-ru",
        "始まる" to "ha-ji-ma-ru",
        "始まり" to "ha-ji-ma-ri",
        "終わる" to "o-wa-ru",
        "終わり" to "o-wa-ri",
        "信じて" to "shin-ji-te",
        "信じる" to "shin-ji-ru",
        "優しさ" to "ya-sa-shi-sa",
        "優しい" to "ya-sa-shi-i",
        "悲しみ" to "ka-na-shi-mi",
        "悲しい" to "ka-na-shi-i",
        "寂しい" to "sa-bi-shi-i",
        "切ない" to "se-tsu-na-i",
        "嬉しい" to "u-re-shi-i",
        "強く" to "tsu-yo-ku",
        "強い" to "tsu-yo-i",
        "静けさ" to "shi-zu-ke-sa",
        "静か" to "shi-zu-ka",
        "一人" to "hi-to-ri",
        "二人" to "fu-ta-ri",
        "一緒" to "i-ssho",
        "場所" to "ba-sho",
        "季節" to "ki-se-tsu",
        "春" to "ha-ru",
        "夏" to "na-tsu",
        "秋" to "a-ki",
        "冬" to "fu-yu"
    )

    fun toHiragana(input: String): String {
        return convertRomajiToKana(input, ROMAJI_TO_HIRAGANA_MAP, "っ")
    }

    fun toKatakana(input: String): String {
        return convertRomajiToKana(input, ROMAJI_TO_KATAKANA_MAP, "ッ")
    }

    /**
     * Converts Japanese text (Kanji, Hiragana, Katakana) to hyphenated Romaji.
     * E.g.
     * "また、心は傷ついた" -> "Ma-ta, ko-ko-ro wa ki-zu-tsu-i-ta"
     * "まだこの痛みに苦しんでいるよ" -> "Ma-da ko-no i-ta-mi ni ku-ru-shin-de i-ru yo"
     */
    fun convertJapaneseLyricsToHyphenatedRomaji(lyrics: String): String {
        if (lyrics.isBlank()) return lyrics
        return lyrics.lines().joinToString("\n") { line ->
            convertLineToHyphenatedRomaji(line)
        }
    }

    private fun convertLineToHyphenatedRomaji(line: String): String {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return ""

        val resultWords = mutableListOf<String>()
        var i = 0
        val len = trimmed.length

        var currentKanaBuffer = StringBuilder()

        fun flushKana() {
            if (currentKanaBuffer.isNotEmpty()) {
                val kanaStr = currentKanaBuffer.toString()
                val romajiSyls = convertKanaToHyphenatedRomaji(kanaStr)
                if (romajiSyls.isNotBlank()) {
                    resultWords.add(romajiSyls)
                }
                currentKanaBuffer.clear()
            }
        }

        while (i < len) {
            val ch = trimmed[i]

            // Check if character is whitespace
            if (ch.isWhitespace()) {
                flushKana()
                i++
                continue
            }

            // Check if character is Japanese punctuation
            if (ch == '、' || ch == '。' || ch == '！' || ch == '？' || ch == ',' || ch == '.' || ch == '!' || ch == '?') {
                flushKana()
                if (resultWords.isNotEmpty()) {
                    val last = resultWords.removeAt(resultWords.size - 1)
                    val punct = when (ch) {
                        '、' -> ","
                        '。' -> "."
                        '！' -> "!"
                        '？' -> "?"
                        else -> ch.toString()
                    }
                    resultWords.add(last + punct)
                }
                i++
                continue
            }

            // Check dictionary for Kanji or compound match first (longest match)
            var matchedKanji: String? = null
            var matchedRomaji: String? = null
            val maxCheckLen = (len - i).coerceAtMost(8)

            for (subLen in maxCheckLen downTo 1) {
                val sub = trimmed.substring(i, i + subLen)
                if (KANJI_DICTIONARY.containsKey(sub)) {
                    matchedKanji = sub
                    matchedRomaji = KANJI_DICTIONARY[sub]
                    break
                }
            }

            if (matchedKanji != null && matchedRomaji != null) {
                flushKana()
                resultWords.add(matchedRomaji)
                i += matchedKanji.length
                continue
            }

            // If it's Hiragana or Katakana or small kana
            if (isKana(ch)) {
                // Check if particle は (wa) or へ (e) or を (o) when surrounded by space or standalone
                val isStandaloneParticle = (ch == 'は' || ch == 'へ' || ch == 'を') &&
                        (i == 0 || trimmed[i - 1].isWhitespace() || trimmed[i - 1] == '、' || isKanji(trimmed[i - 1])) &&
                        (i + 1 == len || trimmed[i + 1].isWhitespace() || trimmed[i + 1] == '、' || isKanji(trimmed[i + 1]))

                if (isStandaloneParticle && currentKanaBuffer.isEmpty()) {
                    val particleRomaji = when (ch) {
                        'は' -> "wa"
                        'へ' -> "e"
                        'を' -> "o"
                        else -> "wa"
                    }
                    resultWords.add(particleRomaji)
                    i++
                    continue
                }

                currentKanaBuffer.append(ch)
                i++
                continue
            }

            // Other characters (alphanumeric, brackets, etc.)
            flushKana()
            resultWords.add(ch.toString())
            i++
        }

        flushKana()

        // Capitalize first letter of line if letters
        val lineStr = resultWords.joinToString(" ")
        return if (lineStr.isNotEmpty()) {
            lineStr.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        } else {
            lineStr
        }
    }

    private fun convertKanaToHyphenatedRomaji(kana: String): String {
        if (kana.isEmpty()) return ""
        val syllables = mutableListOf<String>()
        var i = 0
        var isSmallTsuPending = false

        while (i < kana.length) {
            val ch = kana[i]

            // Check for sokuon (っ or ッ)
            if (ch == 'っ' || ch == 'ッ') {
                isSmallTsuPending = true
                i++
                continue
            }

            // Check 2-char Kana combination (e.g. きゃ, しょ, etc.)
            var matchedSyl: String? = null
            if (i + 2 <= kana.length) {
                val sub2 = kana.substring(i, i + 2)
                if (KANA_TO_ROMAJI_MAP.containsKey(sub2)) {
                    matchedSyl = KANA_TO_ROMAJI_MAP[sub2]
                    i += 2
                }
            }

            // Check 1-char Kana
            if (matchedSyl == null && i < kana.length) {
                val sub1 = kana.substring(i, i + 1)
                matchedSyl = KANA_TO_ROMAJI_MAP[sub1] ?: sub1
                i += 1
            }

            if (matchedSyl != null) {
                if (isSmallTsuPending) {
                    val firstChar = matchedSyl.firstOrNull()?.toString() ?: ""
                    matchedSyl = if (firstChar.isNotEmpty() && firstChar !in listOf("a", "e", "i", "o", "u")) {
                        firstChar + matchedSyl
                    } else {
                        "t$matchedSyl"
                    }
                    isSmallTsuPending = false
                }
                syllables.add(matchedSyl)
            }
        }

        // Return hyphen-joined syllables (e.g. "ma-ta", "ko-ko-ro")
        return syllables.joinToString("-")
    }

    private fun isKana(c: Char): Boolean {
        val code = c.code
        // Hiragana: 0x3040 - 0x309F, Katakana: 0x30A0 - 0x30FF
        return (code in 0x3040..0x309F) || (code in 0x30A0..0x30FF)
    }

    private fun isKanji(c: Char): Boolean {
        val code = c.code
        // Common CJK Unified Ideographs
        return code in 0x4E00..0x9FAF
    }

    private fun convertRomajiToKana(input: String, mapping: Map<String, String>, sokuonChar: String): String {
        if (input.isBlank()) return input

        val sb = StringBuilder()
        var i = 0
        val lower = input.lowercase()

        while (i < input.length) {
            val origChar = input[i]

            // If not ASCII letter, keep original character (punctuation, spaces, kanji, etc.)
            if (!origChar.isLetter() || origChar.code > 127) {
                sb.append(origChar)
                i++
                continue
            }

            // Check for sokuon (small tsu) like "kk", "tt", "ss", "pp" (except 'nn')
            if (i + 1 < input.length && lower[i] == lower[i + 1] && lower[i] !in listOf('a', 'e', 'i', 'o', 'u', 'n')) {
                sb.append(sokuonChar)
                i++
                continue
            }

            // Try 3-char match
            if (i + 3 <= input.length) {
                val sub3 = lower.substring(i, i + 3)
                if (mapping.containsKey(sub3)) {
                    sb.append(mapping[sub3])
                    i += 3
                    continue
                }
            }

            // Try 2-char match
            if (i + 2 <= input.length) {
                val sub2 = lower.substring(i, i + 2)
                if (mapping.containsKey(sub2)) {
                    sb.append(mapping[sub2])
                    i += 2
                    continue
                }
            }

            // Try 1-char match
            val sub1 = lower.substring(i, i + 1)
            if (mapping.containsKey(sub1)) {
                sb.append(mapping[sub1])
                i += 1
                continue
            }

            // Fallback: append original char
            sb.append(origChar)
            i++
        }

        return sb.toString()
    }

    /**
     * Maps original Japanese lyrics (Kanji / Kana / Words) to synchronized syllables,
     * preserving word boundaries and avoiding text clumping / overlapping characters.
     */
    fun mapOriginalTextToLineSyllables(
        sylsInLine: List<com.example.data.TimedSyllable>,
        origLine: String
    ): List<com.example.data.TimedSyllable> {
        if (sylsInLine.isEmpty()) return sylsInLine
        if (origLine.isBlank()) return sylsInLine

        val trimmedLine = origLine.trim()

        // 1. Group syllables into words by detecting end-of-word (joinWithNext == false)
        val wordGroups = mutableListOf<MutableList<com.example.data.TimedSyllable>>()
        var currentGroup = mutableListOf<com.example.data.TimedSyllable>()
        for (syl in sylsInLine) {
            currentGroup.add(syl)
            if (!syl.joinWithNext) {
                wordGroups.add(currentGroup)
                currentGroup = mutableListOf()
            }
        }
        if (currentGroup.isNotEmpty()) {
            wordGroups.add(currentGroup)
        }

        // 2. Tokenize original text into words
        val origTokens = if (trimmedLine.contains(" ")) {
            trimmedLine.split("\\s+".toRegex()).filter { it.isNotBlank() }
        } else {
            segmentJapaneseLine(trimmedLine, wordGroups.size)
        }

        val result = mutableListOf<com.example.data.TimedSyllable>()

        // 3. Map tokens to syllable groups
        for (gIdx in wordGroups.indices) {
            val group = wordGroups[gIdx]
            val token = origTokens.getOrNull(gIdx)

            if (token == null) {
                // Keep original syllable texts converted to Hiragana
                group.forEach { s ->
                    result.add(s.copy(text = toHiragana(s.text)))
                }
                continue
            }

            if (group.size == 1) {
                // 1 syllable -> full token
                result.add(group[0].copy(text = token, joinWithNext = false))
            } else if (token.length == group.size) {
                // Exact 1:1 char to syllable match
                group.forEachIndexed { idx, syl ->
                    result.add(
                        syl.copy(
                            text = token[idx].toString(),
                            joinWithNext = idx < group.size - 1
                        )
                    )
                }
            } else if (token.length < group.size) {
                // E.g. token is "心" (length 1) for 3 syllables (ko-ko-ro)
                // Put character on first syllable, empty text on rest, preserve timing sweep!
                group.forEachIndexed { idx, syl ->
                    if (idx == 0) {
                        result.add(syl.copy(text = token, joinWithNext = true))
                    } else {
                        result.add(syl.copy(text = "", joinWithNext = idx < group.size - 1))
                    }
                }
            } else {
                // token length > group size (e.g. "また、" 3 chars for 2 syllables)
                val charsPerSyl = (token.length / group.size).coerceAtLeast(1)
                var charIdx = 0
                group.forEachIndexed { idx, syl ->
                    val isLast = idx == group.size - 1
                    val chunk = if (isLast) {
                        token.substring(charIdx)
                    } else {
                        val end = (charIdx + charsPerSyl).coerceAtMost(token.length)
                        token.substring(charIdx, end)
                    }
                    charIdx += chunk.length
                    result.add(syl.copy(text = chunk, joinWithNext = !isLast))
                }
            }
        }

        return result
    }

    private fun segmentJapaneseLine(line: String, targetWordCount: Int): List<String> {
        if (targetWordCount <= 1 || line.isEmpty()) return listOf(line)

        val tokens = mutableListOf<String>()
        var i = 0
        val len = line.length

        while (i < len && tokens.size < targetWordCount - 1) {
            val ch = line[i]
            // Check punctuation
            if (ch == '、' || ch == '。' || ch == '！' || ch == '？' || ch == ',' || ch == '!') {
                if (tokens.isNotEmpty()) {
                    tokens[tokens.size - 1] = tokens.last() + ch
                } else {
                    tokens.add(ch.toString())
                }
                i++
                continue
            }

            // Check dictionary matches
            var matchedKanji: String? = null
            for (subLen in (len - i).coerceAtMost(6) downTo 1) {
                val sub = line.substring(i, i + subLen)
                if (KANJI_DICTIONARY.containsKey(sub)) {
                    matchedKanji = sub
                    break
                }
            }

            if (matchedKanji != null) {
                tokens.add(matchedKanji)
                i += matchedKanji.length
            } else {
                // If kana or other character
                tokens.add(ch.toString())
                i++
            }
        }

        if (i < len) {
            tokens.add(line.substring(i))
        }

        return tokens
    }
}
