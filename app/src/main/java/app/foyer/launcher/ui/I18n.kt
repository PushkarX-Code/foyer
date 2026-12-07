package app.foyer.launcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.tv.material3.LocalTextStyle

/**
 * Froyer's languages. Every piece of text on screen passes through [t]: in Hindi it's looked up
 * in [hindi], so adding a translation is one line. Names of apps, films and people stay as they are.
 */
/** Reduce motion, from Settings: still backgrounds and no zoom or glow animations. */
object Motion {
    var reduced by mutableStateOf(false)
}

object Lang {
    /** "auto" follows the TV's language, or "en" / "hi". */
    var setting by mutableStateOf("auto")
    val isHindi: Boolean
        get() = setting == "hi" || (setting == "auto" && java.util.Locale.getDefault().language == "hi")

    fun t(s: String): String {
        if (!isHindi || s.isEmpty()) return s
        hindi[s]?.let { return it }
        for ((re, f) in patterns) re.matchEntire(s)?.let { return f(it) }
        return s
    }

    private val patterns: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        Regex("Hi, (.+)") to { m -> "नमस्ते, ${m.groupValues[1]}" },
        Regex("Edit (.+)") to { m -> "${m.groupValues[1]} बदलें" },
        Regex("(\\d+) min left") to { m -> "${m.groupValues[1]} मिनट बाकी" },
        Regex("(\\d+) h left") to { m -> "${m.groupValues[1]} घंटे बाकी" },
        Regex("(\\d+) h (\\d+) min left") to { m -> "${m.groupValues[1]} घंटे ${m.groupValues[2]} मिनट बाकी" },
        Regex("(\\d+) min") to { m -> "${m.groupValues[1]} मिनट" },
        Regex("(\\d+) h") to { m -> "${m.groupValues[1]} घंटे" },
        Regex("(\\d+) h (\\d+) min") to { m -> "${m.groupValues[1]} घंटे ${m.groupValues[2]} मिनट" },
        Regex("See you tomorrow, (.+)\\.") to { m -> "कल मिलते हैं, ${m.groupValues[1]}।" },
        Regex("Good night, (.+)\\.") to { m -> "शुभ रात्रि, ${m.groupValues[1]}।" },
        Regex("Watch on (.+)") to { m -> "${m.groupValues[1]} पर देखें" },
        Regex("Install (.+)") to { m -> "${m.groupValues[1]} इंस्टॉल करें" },
        Regex("Open (.+)") to { m -> "${m.groupValues[1]} खोलें" },
        Regex("Off in (\\d+) min") to { m -> "${m.groupValues[1]} मिनट में बंद" },
        Regex("(.+) · (\\d+) of (\\d+)") to { m -> "${t(m.groupValues[1])} · ${m.groupValues[3]} में से ${m.groupValues[2]}" },
        Regex("Saved to (.+)") to { m -> "${t(m.groupValues[1])} में सेव हुआ" },
    )

    val hindi: Map<String, String> = mapOf(
        // Tabs and main screens
        "Home" to "होम", "Movies" to "फ़िल्में", "Shows" to "शो", "Live" to "लाइव", "Apps" to "ऐप्स", "Library" to "लाइब्रेरी",
        "Settings" to "सेटिंग", "Search" to "खोजें", "Files" to "फ़ाइलें", "Browser" to "ब्राउज़र", "TV info" to "टीवी जानकारी",
        "App manager" to "ऐप मैनेजर", "Quick settings" to "क्विक सेटिंग",
        "Your apps" to "आपके ऐप्स", "All apps" to "सभी ऐप्स", "Recently used" to "हाल में इस्तेमाल", "Recent" to "हाल के",
        "Games" to "गेम्स", "For you" to "आपके लिए", "Popular to stream" to "स्ट्रीमिंग में लोकप्रिय", "Top rated" to "टॉप रेटेड",
        "Continue watching" to "देखना जारी रखें", "Watch Next" to "आगे देखें", "My list" to "मेरी सूची", "In My list" to "मेरी सूची में",
        "Add to My list" to "मेरी सूची में जोड़ें", "Remove from My list" to "मेरी सूची से हटाएँ", "Clear My list" to "मेरी सूची साफ़ करें",
        "Films and series" to "फ़िल्में और सीरीज़", "Movie" to "फ़िल्म", "Series" to "सीरीज़", "Watch" to "देखें",
        "Find where to watch" to "कहाँ देखें, खोजें",
        "Press + on any film or series and it's saved here. Your list stays on this TV." to "किसी भी फ़िल्म या सीरीज़ पर + दबाएँ, वह यहाँ सेव हो जाएगी। आपकी सूची इसी टीवी पर रहती है।",
        "Search films, series and apps" to "फ़िल्में, सीरीज़ और ऐप्स खोजें",
        "Search films, series and apps, or press the mic button" to "फ़िल्में, सीरीज़ और ऐप्स खोजें, या माइक बटन दबाएँ",
        "Find any film or series and where it streams, or one of your apps." to "कोई भी फ़िल्म या सीरीज़ और वह कहाँ चल रही है, या अपना कोई ऐप खोजें।",
        "Find one of your apps." to "अपना कोई ऐप खोजें।", "Search by voice" to "बोलकर खोजें", "Say a film, series or app" to "फ़िल्म, सीरीज़ या ऐप का नाम बोलें",
        "Searching…" to "खोज रहे हैं…", "Loading…" to "लोड हो रहा है…", "Loading" to "लोड हो रहा है",
        "Can't reach the artwork service. Check the TV's internet connection." to "आर्टवर्क सेवा तक नहीं पहुँच पा रहे। टीवी का इंटरनेट कनेक्शन जाँचें।",

        // Genres and rows
        "Action" to "एक्शन", "Adventure" to "एडवेंचर", "Action & Adventure" to "एक्शन और एडवेंचर", "Animation" to "एनिमेशन",
        "Comedy" to "कॉमेडी", "Crime" to "क्राइम", "Documentary" to "डॉक्यूमेंट्री", "Drama" to "ड्रामा", "Family" to "फ़ैमिली",
        "Fantasy" to "फ़ैंटेसी", "History" to "इतिहास", "Horror" to "हॉरर", "Music" to "संगीत", "Mystery" to "मिस्ट्री",
        "News" to "समाचार", "Reality" to "रियलिटी", "Romance" to "रोमांस", "Science Fiction" to "साइंस फ़िक्शन",
        "Science fiction" to "साइंस फ़िक्शन", "Sci-Fi & Fantasy" to "साइ-फ़ाई और फ़ैंटेसी", "Sci-fi and fantasy" to "साइ-फ़ाई और फ़ैंटेसी",
        "Soap" to "धारावाहिक", "Talk" to "टॉक शो", "Thriller" to "थ्रिलर", "War" to "युद्ध", "War & Politics" to "युद्ध और राजनीति",
        "Western" to "वेस्टर्न", "Hindi" to "हिंदी", "Cartoons" to "कार्टून", "Animated films" to "एनिमेटेड फ़िल्में", "Family films" to "फ़ैमिली फ़िल्में",
        "Other" to "अन्य", "Favourites" to "पसंदीदा",

        // Common words and buttons
        "On" to "चालू", "Off" to "बंद", "Auto" to "ऑटो", "Next" to "आगे", "Back" to "पीछे", "Done" to "हो गया", "Cancel" to "रद्द करें",
        "Close" to "बंद करें", "Save" to "सेव करें", "Delete" to "हटाएँ", "Clear" to "साफ़ करें", "Open" to "खोलें", "Edit" to "बदलें",
        "Add" to "जोड़ें", "Move" to "खिसकाएँ", "Hide" to "छिपाएँ", "Show" to "दिखाएँ", "Skip" to "छोड़ें", "Start" to "शुरू करें",
        "Dismiss" to "हटाएँ", "Try again" to "फिर कोशिश करें", "Reload" to "फिर से लोड करें", "Forward" to "आगे",
        "Not now" to "अभी नहीं", "Get started" to "शुरू करें", "Turn on" to "चालू करें", "Open settings" to "सेटिंग खोलें",
        "Uninstall" to "अनइंस्टॉल", "App info" to "ऐप जानकारी", "Selected" to "चुना गया", "Not set" to "सेट नहीं", "None found" to "कोई नहीं मिला",
        "None reported" to "कोई नहीं", "Working…" to "हो रहा है…", "Checking…" to "जाँच रहे हैं…", "Downloading…" to "डाउनलोड हो रहा है…",
        "Connected" to "कनेक्टेड", "Not connected" to "कनेक्टेड नहीं", "Not supported" to "सपोर्ट नहीं", "Right now" to "अभी",
        "Standard" to "स्टैंडर्ड", "Compact" to "कॉम्पैक्ट", "Size" to "आकार", "Name" to "नाम", "Colour" to "रंग", "Avatar" to "अवतार",
        "Something went wrong" to "कुछ गड़बड़ हो गई", "Safe mode" to "सेफ़ मोड", "Use TV home" to "टीवी का होम इस्तेमाल करें",

        // Overlays and app menu
        "Add to row" to "पंक्ति में जोड़ें", "In this row" to "इस पंक्ति में", "Create row" to "पंक्ति बनाएँ", "New row" to "नई पंक्ति",
        "Row name" to "पंक्ति का नाम", "Order and rows" to "क्रम और पंक्तियाँ", "Reset app order" to "ऐप का क्रम रीसेट करें",
        "Screen off" to "स्क्रीन बंद", "Standby now" to "अभी स्टैंडबाय", "Sleep timer" to "स्लीप टाइमर", "Picture" to "पिक्चर",
        "Mode and brightness" to "मोड और ब्राइटनेस", "Sound" to "आवाज़", "Mode and speakers" to "मोड और स्पीकर",
        "Remotes and devices" to "रिमोट और डिवाइस", "Start now" to "अभी शुरू करें", "Screensaver" to "स्क्रीनसेवर",
        "The TV turns off in 1 minute. Open Quick settings in Froyer to keep watching." to "टीवी 1 मिनट में बंद होगा। देखते रहने के लिए Froyer में क्विक सेटिंग खोलें।",
        "USB drive" to "USB ड्राइव", "This TV" to "यह टीवी", "This folder is empty." to "यह फ़ोल्डर खाली है।",
        "Allow access" to "अनुमति दें", "Allow access to see what's on this TV and on USB drives." to "इस टीवी और USB ड्राइव पर क्या है, देखने की अनुमति दें।",
        "No video player on this TV. VLC is free on the Play Store." to "इस टीवी पर वीडियो प्लेयर नहीं है। VLC, Play Store पर मुफ़्त है।",
        "No music player on this TV. VLC is free on the Play Store." to "इस टीवी पर म्यूज़िक प्लेयर नहीं है। VLC, Play Store पर मुफ़्त है।",

        // Live TV
        "Loading channels…" to "चैनल लोड हो रहे हैं…", "This channel isn't available right now" to "यह चैनल अभी उपलब्ध नहीं है",
        "No channels found. Add a playlist link in Settings, Movies and shows." to "कोई चैनल नहीं मिला। सेटिंग › फ़िल्में और शो में प्लेलिस्ट लिंक जोड़ें।",
        "Add to Favourites" to "पसंदीदा में जोड़ें", "Remove from Favourites" to "पसंदीदा से हटाएँ", "Your playlist" to "आपकी प्लेलिस्ट", "Channel" to "चैनल",

        // Profiles and Kids
        "Who's watching?" to "कौन देख रहा है?", "Edit profiles" to "प्रोफ़ाइल बदलें", "Add profile" to "प्रोफ़ाइल जोड़ें", "New profile" to "नई प्रोफ़ाइल",
        "Profiles" to "प्रोफ़ाइल", "Profile" to "प्रोफ़ाइल", "Kids" to "बच्चे", "Kids profile" to "बच्चों की प्रोफ़ाइल", "Me" to "मैं",
        "Current profile" to "मौजूदा प्रोफ़ाइल", "Switch profile" to "प्रोफ़ाइल बदलें", "Type a name" to "नाम लिखें",
        "Add everyone who uses this TV. Kids profiles get their own space." to "इस टीवी को इस्तेमाल करने वाले सभी को जोड़ें। बच्चों की प्रोफ़ाइल को अपनी अलग जगह मिलती है।",
        "Parent PIN" to "पैरेंट PIN", "Choose a parent PIN" to "पैरेंट PIN चुनें", "Enter it again" to "फिर से डालें",
        "Wrong PIN" to "गलत PIN", "PINs didn't match" to "PIN मेल नहीं खाए", "Limits" to "सीमाएँ", "Daily limit" to "रोज़ की सीमा",
        "Bedtime" to "सोने का समय", "No limit" to "कोई सीमा नहीं", "Apps they can open" to "वे कौन से ऐप खोल सकते हैं",
        "Time's up" to "समय खत्म", "30 more minutes" to "30 मिनट और", "No apps yet. Ask a grown-up to add some." to "अभी कोई ऐप नहीं। किसी बड़े से जोड़ने को कहें।",

        // Settings sections and rows
        "Home screen" to "होम स्क्रीन", "Start-up" to "स्टार्ट-अप", "Movies and shows" to "फ़िल्में और शो", "Inputs" to "इनपुट",
        "Display and sound" to "डिस्प्ले और आवाज़", "Network and accounts" to "नेटवर्क और अकाउंट", "Remotes and accessories" to "रिमोट और एक्सेसरी",
        "Performance" to "परफ़ॉर्मेंस", "Updates" to "अपडेट", "Privacy" to "प्राइवेसी", "System" to "सिस्टम", "About" to "जानकारी",
        "Language and accessibility" to "भाषा और सुलभता", "Quit Froyer" to "Froyer बंद करें",
        "The TV's own home screen until you open Froyer again" to "Froyer दोबारा खोलने तक टीवी की अपनी होम स्क्रीन",
        "Froyer is the TV's home screen. Restore the TV's own first." to "Froyer टीवी की होम स्क्रीन है। पहले टीवी की अपनी होम स्क्रीन वापस लाएँ।", "Button shortcuts" to "बटन शॉर्टकट", "Add a button" to "बटन जोड़ें",
        "Press a button on the remote" to "रिमोट पर कोई बटन दबाएँ", "Nothing happening? Turn the Home button service off and on once." to "कुछ नहीं हो रहा? होम बटन सेवा एक बार बंद करके चालू करें।",
        "Does" to "क्या करे", "Opens an app" to "ऐप खोले", "Remove shortcut" to "शॉर्टकट हटाएँ", "Nothing" to "कुछ नहीं",
        "Rename" to "नाम बदलें", "Tile" to "टाइल", "Own icon" to "अपना आइकन", "Test patterns" to "टेस्ट पैटर्न", "Hidden menus" to "छिपे मेन्यू",
        "Looking…" to "खोज रहे हैं…", "This TV doesn't share any." to "यह टीवी कोई साझा नहीं करता।",
        "Full-screen pictures for setting up the picture and spotting dead pixels. Left and right change pattern." to "पिक्चर सेट करने और डेड पिक्सेल देखने के लिए फ़ुल-स्क्रीन तस्वीरें। बाएँ-दाएँ से पैटर्न बदलें।",
        "Factory and engineering screens this TV lets apps open. They can change calibration or reset the TV, so only change what you understand." to "फ़ैक्टरी और इंजीनियरिंग स्क्रीन जिन्हें यह टीवी खोलने देता है। ये कैलिब्रेशन बदल सकती हैं या टीवी रीसेट कर सकती हैं, इसलिए वही बदलें जो आप समझते हैं।", "Feel" to "अनुभव", "Interface sounds" to "इंटरफ़ेस की आवाज़ें",
        "Controller vibration" to "कंट्रोलर वाइब्रेशन", "Game controllers only. TV remotes can't vibrate." to "सिर्फ़ गेम कंट्रोलर। टीवी रिमोट वाइब्रेट नहीं करते।", "Language" to "भाषा", "Reduce motion" to "कम एनिमेशन",
        "Fewer animations and moving backgrounds" to "कम एनिमेशन और स्थिर बैकग्राउंड", "Spoken feedback and text size" to "बोलकर जानकारी और टेक्स्ट का आकार",
        "Home button service" to "होम बटन सेवा", "Use as home screen" to "होम स्क्रीन के रूप में इस्तेमाल करें", "Pro mode" to "प्रो मोड",
        "Pro mode: working…" to "प्रो मोड: हो रहा है…", "Run setup again" to "सेटअप फिर से चलाएँ",
        "This is the TV's home screen." to "यह टीवी की होम स्क्रीन है।", "The Home button opens this home screen." to "होम बटन यही होम स्क्रीन खोलता है।",
        "Paused: Home opens the TV's own home screen." to "रुका हुआ: होम बटन टीवी की अपनी होम स्क्रीन खोलता है।",
        "Not set up: Home still opens the TV's own home screen." to "सेटअप नहीं: होम बटन अभी भी टीवी की अपनी होम स्क्रीन खोलता है।",
        "Back up now" to "अभी बैकअप लें", "Restore" to "रीस्टोर करें", "Backup" to "बैकअप", "No backup found" to "कोई बैकअप नहीं मिला",
        "Couldn't save the backup" to "बैकअप सेव नहीं हो सका", "the USB drive" to "USB ड्राइव", "this TV" to "इस टीवी",
        "Show on Home" to "होम पर दिखाएँ", "On Home" to "होम पर", "Top Shelf" to "टॉप शेल्फ़", "Only what I can watch" to "सिर्फ़ जो मैं देख सकूँ",
        "On services installed on this TV" to "इस टीवी पर इंस्टॉल सेवाओं पर", "Region" to "क्षेत्र", "Data saver" to "डेटा सेवर",
        "Clear cached artwork" to "सेव आर्टवर्क साफ़ करें", "Artwork" to "आर्टवर्क", "Not set up" to "सेटअप नहीं", "Can't reach TMDB" to "TMDB तक नहीं पहुँच पा रहे",
        "Check for updates" to "अपडेट जाँचें", "Check for update" to "अपडेट जाँचें", "Check automatically" to "अपने आप जाँचें",
        "Update ready" to "अपडेट तैयार है", "No newer version yet. Try again later." to "अभी नया वर्ज़न नहीं है। बाद में फिर जाँचें।",
        "Download failed" to "डाउनलोड नहीं हुआ", "Couldn't check. Check the internet connection." to "जाँच नहीं हो सकी। इंटरनेट कनेक्शन जाँचें।",
        "The update didn't download. Check the internet connection." to "अपडेट डाउनलोड नहीं हुआ। इंटरनेट कनेक्शन जाँचें।",
        "The update didn't install. Try again." to "अपडेट इंस्टॉल नहीं हुआ। फिर कोशिश करें।",
        "Allow installing apps, then press Install again." to "ऐप इंस्टॉल करने की अनुमति दें, फिर से इंस्टॉल दबाएँ।",
        "Allow Froyer to install apps, then press Check again." to "Froyer को ऐप इंस्टॉल करने की अनुमति दें, फिर से जाँचें दबाएँ।",
        "Confirm the install on screen." to "स्क्रीन पर इंस्टॉल की पुष्टि करें।",
        "Performance mode" to "परफ़ॉर्मेंस मोड", "Lite" to "लाइट", "Premium" to "प्रीमियम",
        "When it starts" to "चालू होने पर", "Show app sizes" to "ऐप का आकार दिखाएँ",
        "Keyboard" to "कीबोर्ड", "Storage" to "स्टोरेज", "Security" to "सुरक्षा", "Accessibility" to "सुलभता", "Developer options" to "डेवलपर विकल्प",
        "About this TV" to "इस टीवी के बारे में", "All TV settings" to "टीवी की सभी सेटिंग", "Date and time" to "तारीख और समय",
        "Captions" to "कैप्शन", "Cast" to "कास्ट", "Device name" to "डिवाइस का नाम", "Wi-Fi" to "वाई-फ़ाई", "Bluetooth" to "ब्लूटूथ",
        "Network and internet" to "नेटवर्क और इंटरनेट", "Accounts and sign-in" to "अकाउंट और साइन-इन", "Display and picture" to "डिस्प्ले और पिक्चर",
        "Networks and connection" to "नेटवर्क और कनेक्शन", "Ethernet, proxy and IP settings" to "ईथरनेट, प्रॉक्सी और IP सेटिंग",
        "Google and other accounts on this TV" to "इस टीवी पर Google और अन्य अकाउंट", "Resolution, picture mode and brightness" to "रिज़ॉल्यूशन, पिक्चर मोड और ब्राइटनेस",
        "Sound mode, speakers and audio output" to "साउंड मोड, स्पीकर और ऑडियो आउटपुट", "Ambient mode and when the screen turns off" to "एम्बिएंट मोड और स्क्रीन कब बंद हो",
        "Subtitle style and language" to "सबटाइटल का स्टाइल और भाषा", "Pair a remote, game controller or headphones" to "रिमोट, गेम कंट्रोलर या हेडफ़ोन जोड़ें",
        "Time zone and 12 or 24 hour clock" to "टाइम ज़ोन और 12 या 24 घंटे की घड़ी", "Language of menus on this TV" to "इस टीवी के मेन्यू की भाषा",
        "On-screen keyboard and input" to "ऑन-स्क्रीन कीबोर्ड और इनपुट", "Free up space on this TV" to "इस टीवी पर जगह खाली करें",
        "Permissions, storage and uninstalling" to "अनुमतियाँ, स्टोरेज और अनइंस्टॉल", "Location, usage and diagnostics" to "लोकेशन, इस्तेमाल और डायग्नॉस्टिक्स",
        "Unknown sources and restrictions" to "अनजान स्रोत और पाबंदियाँ", "Text, contrast and Froyer's Home button service" to "टेक्स्ट, कंट्रास्ट और Froyer की होम बटन सेवा",
        "Debugging and advanced options" to "डीबगिंग और एडवांस विकल्प", "Model, Android version, restart and reset" to "मॉडल, Android वर्ज़न, रीस्टार्ट और रीसेट",
        "Everything in the TV's Settings app" to "टीवी के सेटिंग ऐप में सब कुछ", "Chromecast built-in and the name phones see" to "Chromecast और फ़ोन पर दिखने वाला नाम",
        "The name phones see when casting" to "कास्ट करते समय फ़ोन पर दिखने वाला नाम",
        "This TV keeps these in its own Settings app." to "यह टीवी इन्हें अपने सेटिंग ऐप में रखता है।",
        "This TV doesn't share its inputs. Use the remote's Input button." to "यह टीवी अपने इनपुट नहीं बताता। रिमोट का इनपुट बटन इस्तेमाल करें।",
        "This TV" to "यह टीवी", "Model" to "मॉडल", "Firmware" to "फ़र्मवेयर", "Processor" to "प्रोसेसर", "Memory" to "मेमोरी",
        "Send a compatibility report" to "कम्पैटिबिलिटी रिपोर्ट भेजें", "Hide compatibility report" to "कम्पैटिबिलिटी रिपोर्ट छिपाएँ",
        "Switched off on this model" to "इस मॉडल पर बंद", "Nothing personal is included." to "कोई निजी जानकारी शामिल नहीं है।",
        "Scan to send" to "भेजने के लिए स्कैन करें", "Send report" to "रिपोर्ट भेजें", "Hide report" to "रिपोर्ट छिपाएँ", "Report" to "रिपोर्ट",

        // Screensaver
        "Nature" to "प्रकृति", "Space" to "अंतरिक्ष", "Your photos" to "आपकी फ़ोटो", "Clock only" to "सिर्फ़ घड़ी", "Clock" to "घड़ी",
        "Weather" to "मौसम", "City" to "शहर", "For example Mumbai" to "जैसे मुंबई", "Change picture every" to "तस्वीर बदलें हर",
        "Every minute" to "हर मिनट", "Every 3 minutes" to "हर 3 मिनट", "Use as TV screensaver" to "टीवी स्क्रीनसेवर के रूप में इस्तेमाल करें",
        "No photos on this TV or USB drive" to "इस टीवी या USB ड्राइव पर कोई फ़ोटो नहीं", "Cloudy" to "बादल", "Mostly clear" to "ज़्यादातर साफ़",
        "Partly cloudy" to "आंशिक बादल", "Rain" to "बारिश", "Showers" to "बौछारें", "Drizzle" to "बूंदाबांदी", "Fog" to "कोहरा",
        "Snow" to "बर्फ़", "Snow showers" to "बर्फ़ की बौछारें", "Thunderstorm" to "आंधी-तूफ़ान",
        "Done. This is now the TV's screensaver. The TV's settings decide when it starts." to "हो गया। अब यह टीवी का स्क्रीनसेवर है। यह कब शुरू हो, टीवी की सेटिंग तय करती है।",
        "This TV kept its own screensaver." to "इस टीवी ने अपना स्क्रीनसेवर रखा।",

        // Tools: TV info, speed test, app manager, privacy
        "Overview" to "ओवरव्यू", "Speed test" to "स्पीड टेस्ट", "Start test" to "टेस्ट शुरू करें", "Test again" to "फिर से टेस्ट करें",
        "Testing download speed…" to "डाउनलोड स्पीड जाँच रहे हैं…", "Download speed and response time" to "डाउनलोड स्पीड और रिस्पॉन्स टाइम",
        "Uses Cloudflare's speed test servers. About 20 to 100 MB of data." to "Cloudflare के स्पीड टेस्ट सर्वर इस्तेमाल करता है। लगभग 20 से 100 MB डेटा।",
        "Couldn't reach the test server. Check the connection." to "टेस्ट सर्वर तक नहीं पहुँच पाए। कनेक्शन जाँचें।",
        "Enough for 4K HDR" to "4K HDR के लिए काफ़ी", "Enough for 4K" to "4K के लिए काफ़ी", "Enough for HD" to "HD के लिए काफ़ी",
        "Enough for SD" to "SD के लिए काफ़ी", "Too slow for smooth streaming" to "आसान स्ट्रीमिंग के लिए बहुत धीमा",
        "Excellent" to "बेहतरीन", "Good" to "अच्छा", "Fair" to "ठीक", "Weak" to "कमज़ोर", "Signal" to "सिग्नल", "Network" to "नेटवर्क",
        "Connection" to "कनेक्शन", "Link speed" to "लिंक स्पीड", "IP address" to "IP पता", "Memory free now" to "अभी खाली मेमोरी",
        "Storage free" to "खाली स्टोरेज", "Screen" to "स्क्रीन",
        "Clean-up" to "सफ़ाई", "Nothing to clean up on this TV." to "इस टीवी पर साफ़ करने को कुछ नहीं।",
        "Switch everything back on" to "सब फिर से चालू करें", "Not used this week" to "इस हफ़्ते इस्तेमाल नहीं हुआ",
        "Used today" to "आज इस्तेमाल हुआ", "Used yesterday" to "कल इस्तेमाल हुआ", "Kept by the TV" to "टीवी ने रखा",
        "It caused problems on TVs like this one." to "इस जैसे टीवी पर इससे दिक्कतें हुईं।",
        "Uninstall, storage and permissions" to "अनइंस्टॉल, स्टोरेज और अनुमतियाँ",
        "Clean-up needs USB debugging. Turn it on in Developer options, then try again." to "सफ़ाई के लिए USB डीबगिंग चाहिए। डेवलपर विकल्प में चालू करें, फिर कोशिश करें।",
        "Block ads and trackers" to "विज्ञापन और ट्रैकर रोकें", "Ads and trackers" to "विज्ञापन और ट्रैकर", "Ads, trackers and adult sites" to "विज्ञापन, ट्रैकर और वयस्क साइटें",
        "Harmful sites only" to "सिर्फ़ हानिकारक साइटें", "Blocking is off." to "ब्लॉकिंग बंद है।", "Private DNS" to "प्राइवेट DNS",
        "The TV's normal DNS" to "टीवी का सामान्य DNS", "On for every app. Changes reach apps as they reconnect." to "हर ऐप के लिए चालू। ऐप दोबारा कनेक्ट होने पर बदलाव लागू होंगे।",
        "Blocking needs USB debugging. Turn it on in Developer options, then try again." to "ब्लॉकिंग के लिए USB डीबगिंग चाहिए। डेवलपर विकल्प में चालू करें, फिर कोशिश करें।",
        "This TV doesn't support Private DNS, so blocking can't be switched on." to "यह टीवी प्राइवेट DNS सपोर्ट नहीं करता, इसलिए ब्लॉकिंग चालू नहीं हो सकती।",
        "Usage reports" to "इस्तेमाल की रिपोर्ट", "Reports sent to Xiaomi and Google" to "Xiaomi और Google को भेजी जाने वाली रिपोर्ट",
        "Private mode" to "प्राइवेट मोड", "Private mode is on" to "प्राइवेट मोड चालू है", "Private" to "प्राइवेट",
        "Include all recently used apps" to "हाल में इस्तेमाल सभी ऐप शामिल करें",
        "Done. Recently used now includes apps opened outside Froyer." to "हो गया। हाल में इस्तेमाल में अब Froyer के बाहर खोले गए ऐप भी हैं।",
        "This TV didn't allow it. Recently used still shows the apps you open from Froyer." to "इस टीवी ने अनुमति नहीं दी। हाल में इस्तेमाल में अब भी Froyer से खोले गए ऐप दिखेंगे।",
        "Look at the TV: allow debugging if it asks." to "टीवी देखें: पूछे तो डीबगिंग की अनुमति दें।",
        "Look at the TV: if it asks to allow debugging, choose Always allow, then OK." to "टीवी देखें: अगर डीबगिंग की अनुमति माँगे, तो हमेशा अनुमति दें चुनें, फिर OK।",
        "Allow debugging?" to "डीबगिंग की अनुमति दें?",
        "Debugging is off. Turn on USB debugging in Developer options, then try again." to "डीबगिंग बंद है। डेवलपर विकल्प में USB डीबगिंग चालू करें, फिर कोशिश करें।",
        "Debugging is off. Turn on Developer options and USB debugging in the TV's settings, then try again." to "डीबगिंग बंद है। टीवी की सेटिंग में डेवलपर विकल्प और USB डीबगिंग चालू करें, फिर कोशिश करें।",
        "The TV didn't allow it. Try again and choose Always allow." to "टीवी ने अनुमति नहीं दी। फिर कोशिश करें और हमेशा अनुमति दें चुनें।",
        "The TV didn't allow it. Try again and choose Always allow on the TV's prompt." to "टीवी ने अनुमति नहीं दी। फिर कोशिश करें और टीवी पर हमेशा अनुमति दें चुनें।",
        "The TV didn't change anything." to "टीवी ने कुछ नहीं बदला।", "The TV refused the change." to "टीवी ने बदलाव से मना किया।",
        "Couldn't change it: turn USB debugging on in Developer options and try again." to "बदल नहीं सके: डेवलपर विकल्प में USB डीबगिंग चालू करें और फिर कोशिश करें।",

        // Setup
        "A fast, ad-free home for your TV." to "आपके टीवी के लिए तेज़, बिना विज्ञापन वाला होम।", "Use the Home button" to "होम बटन इस्तेमाल करें",
        "Done. Home now opens here." to "हो गया। अब होम बटन यहीं खुलता है।",
        "In Accessibility, turn on Froyer Home button, then press Back." to "सुलभता में Froyer होम बटन चालू करें, फिर पीछे दबाएँ।",
        "Greyed out? Settings, Apps, Froyer, Allow restricted settings." to "धुंधला दिख रहा है? सेटिंग › ऐप्स › Froyer › प्रतिबंधित सेटिंग की अनुमति दें।",
        "Done. No flash at start-up." to "हो गया। स्टार्ट-अप पर कोई झलक नहीं।",
        "No flash of the old home screen at start-up. Needs USB debugging." to "स्टार्ट-अप पर पुरानी होम स्क्रीन नहीं दिखेगी। USB डीबगिंग चाहिए।",
        "You're all set" to "सब तैयार है", "Change anything later in Settings." to "बाद में सेटिंग में कुछ भी बदलें।", "Finish setup" to "सेटअप पूरा करें",
        "Done. Froyer is now the TV's home screen." to "हो गया। Froyer अब टीवी की होम स्क्रीन है।",
        "Done. Home opens the TV's own home screen." to "हो गया। होम बटन टीवी की अपनी होम स्क्रीन खोलता है।",
        "Done. The TV's own home screen is back on." to "हो गया। टीवी की अपनी होम स्क्रीन फिर से चालू है।",
        "Your TV's own home screen is on for now." to "अभी के लिए टीवी की अपनी होम स्क्रीन चालू है।",
        "Restore the TV's home screen" to "टीवी की होम स्क्रीन वापस लाएँ", "Pro mode switched off" to "प्रो मोड बंद हुआ", "Pro mode result" to "प्रो मोड का नतीजा",
        "Needs the Home button service" to "होम बटन सेवा चाहिए", "Needs the Home button service." to "होम बटन सेवा चाहिए।",
        "The Home button service still sends you to Froyer." to "होम बटन सेवा अब भी आपको Froyer पर लाती है।",
        "The TV kept its own home screen." to "टीवी ने अपनी होम स्क्रीन रखी।",
        "Confirm on screen. The home screen restarts when it's done." to "स्क्रीन पर पुष्टि करें। पूरा होने पर होम स्क्रीन रीस्टार्ट होगी।",
        "Other home screens" to "दूसरी होम स्क्रीन", "Safety rules active" to "सुरक्षा नियम लागू",

        // Browser
        "Search or type a web address" to "खोजें या वेब पता लिखें", "Say a website or a search" to "वेबसाइट या खोज बोलें", "Start page" to "शुरुआती पेज",
        "Saved to Downloads" to "डाउनलोड में सेव हुआ", "Downloading" to "डाउनलोड हो रहा है",
    )
}

/** Text that follows Froyer's language. Same parameters as TV Material's Text. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) = androidx.tv.material3.Text(
    Lang.t(text), modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign,
    lineHeight, overflow, softWrap, maxLines, minLines, onTextLayout, style,
)

/** Styled text (names, wordmarks) is shown as given. */
@Composable
fun Text(
    text: androidx.compose.ui.text.AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    style: TextStyle = LocalTextStyle.current,
) = androidx.tv.material3.Text(
    text, modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign,
    lineHeight, overflow, softWrap, maxLines, minLines, emptyMap(), {}, style,
)
