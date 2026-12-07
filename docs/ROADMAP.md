# Froyer roadmap

Compared feature by feature with Apple TV (tvOS 26), Amazon Fire TV (Fire OS and
Vega OS, 2026) and Google TV (with Gemini, 2026), plus Projectivy Launcher and
Xiaomi PatchWall. Status: **Done**, **Planned**, **New** (added from this
comparison) or **Not possible** (no app on Android TV is allowed to do it).

## Feature comparison

### Home screen and browsing
| Feature | Seen on | Froyer |
|---|---|---|
| Full-screen featured title with logo | Apple, Google, Fire | Done |
| For you, Movies, Shows, Apps, Library tabs | Google | Done |
| Rows by genre and "Top rated" | Google, Fire | Done |
| Only titles from services you have | Google | Planned |
| Press a title, open it in the right app | Google, Fire, Apple | Planned (exact-title links) |
| Watchlist | Google, Apple ("Up Next") | Done (My list, on the TV only) |
| Continue watching from other apps | Google, Apple, Fire | Done where the TV allows it; most TVs keep it for their own home |
| **Top Shelf**: focusing an app shows that service's titles in the hero | Apple | Done |
| **Recent apps** row | Apple (double-press Home) | Done (apps opened from Froyer; the TV's own history too when allowed) |
| **Recommendations from what you save and open**, computed on the TV | Google, Fire | New (on-device only, no tracking) |
| Games row | Apple, Google | Done |
| Inputs (HDMI, AV) on Home | PatchWall, Projectivy | Done |
| Arrange, pin and group apps; custom rows | Projectivy | Done (hold OK on an app) |
| Hide apps | Projectivy | Done |
| Rename apps, custom icons | Projectivy | Planned (nice extra) |

### Search and voice
| Feature | Seen on | Froyer |
|---|---|---|
| Search across films, shows, apps and channels | All | Done (channels with the Live tab) |
| Voice search from the remote's mic button | All | Done: mic opens Froyer search already listening, using the TV's Google speech recognition; a mic icon in search where the remote sends the button straight to the assistant |
| AI assistant (Gemini, Siri, Alexa+) | All | Not possible to replace; the TV's own assistant keeps working |

### Live TV
| Feature | Seen on | Froyer |
|---|---|---|
| Free live channels | Google (Freeplay), Fire (Channels) | Planned (Live tab, iptv-org) |
| Channel up and down, info overlay, favourites | Google, Fire | Planned |
| Programme guide (EPG) | Google, Fire | New (where the channel list provides one) |
| Your own playlist link | IPTV players | Planned |

### Profiles and family
| Feature | Seen on | Froyer |
|---|---|---|
| Several profiles, each with its own list and layout | Apple, Google, Fire | New (Froyer profiles) |
| Kids profile with approved apps only | Google, Fire | Planned |
| PIN lock, daily time limit, bedtime | Google, Fire | Planned |

### Screensaver and ambient
| Feature | Seen on | Froyer |
|---|---|---|
| Photo screensaver: nature, places, space | Apple (Aerials), Google (Ambient) | Done (Wikimedia Commons featured pictures, credited on screen) |
| Films and series screensaver | Google | Done |
| Your own photos (USB or TV storage) | Google (Photos), Fire | Done |
| Clock and weather widgets on the screensaver | Fire (Ambient), Google | Done (weather from Open-Meteo, no account) |
| Clock-only dark mode | Apple, Google | Done (moves every minute against burn-in) |

### Quick controls and system
| Feature | Seen on | Froyer |
|---|---|---|
| Quick panel: picture, sound, inputs, Wi-Fi, timer | Google, Apple (Control Center) | Done |
| Cast (Chromecast built-in) | Google | Works as before (part of the TV, not the home screen). Done: Cast tile with the TV's cast name and a shortcut to cast settings; casting status in TV info |
| **Sleep timer** | Google, Fire | Done (needs the Home button service or Pro mode) |
| **Data saver** (lighter artwork, no prefetch) | Fire (data monitoring) | Done |
| Full settings links (display, sound, network, remotes, system) | All | Done |
| HDMI input switching | PatchWall, Projectivy | Done (Settings, Home, Quick settings) |
| Start on a chosen app or input | Projectivy | Done |
| Speed test, device info, storage | Fire, Projectivy | Done (TV info) |
| USB drive pop-up and Files | PatchWall, Fire | Done |
| App manager and debloat | Projectivy, cleanyourtv | Done (clean-up is reversible and skips anything the TV needs) |
| Display test patterns, engineering menus | Projectivy | Planned (nice extra) |
| **Block ads and trackers on the whole TV** | Brave-style idea; AdGuard DNS | Done (Private DNS through debugging; local DNS-only VPN not built): filtering DNS (Private DNS with Pro mode, local DNS-only VPN otherwise), allow list. Blocks Xiaomi promotions, trackers, banner ads in free apps. Cannot block YouTube or Prime Video ads: those come in the same stream as the video |
| **Built-in browser** | Fire TV (Silk), Apple (none), Google (none) | Done: Android System WebView, cursor and scroll modes for the remote, voice address entry, EasyList/EasyPrivacy ad and tracker blocking, private mode, quick tiles, downloads with APK install. Netflix/Prime websites won't play in any TV browser |
| Backup and restore | Projectivy | Planned |
| In-app updates | Projectivy | Done |
| Default home with no computer | Projectivy | Done (Home button service, Pro mode with safety checks) |
| Crash safety net | (none) | Done |
| Remote safety list and compatibility report | (none) | Done |
| Remap remote buttons (PatchWall, Netflix keys) | Projectivy | Planned (nice extra) |

### Accessibility and language
| Feature | Seen on | Froyer |
|---|---|---|
| Screen reader labels (TalkBack, VoiceView) | All | New (label every control) |
| Larger text and high contrast in Froyer | All | New |
| Captions, magnification, colour correction | All | Done through the TV's settings |
| Hindi and other languages | All | Planned |

### Not possible for any app
AirPlay, FaceTime, karaoke with a phone microphone, Siri, Alexa or Gemini
replacement, smart-home camera dashboards, Google or Amazon account profiles,
changing the video quality inside other apps, reading what you watched inside
Netflix or Prime. The TV's own versions of these keep working alongside Froyer.

## Build order

1. **Safety and reach** (done): crash safety net, Froyer's own search with
   remote voice,
   remote safety list, compatibility report, device details.
2. **Daily use** (done): quick panel with sleep timer and Cast tile, inputs on Home and
   start-up choice, arrange apps and custom rows, recent apps row, Top Shelf,
   games row.
3. **Screensaver** (done): nature, space, films, your photos, clock only,
   clock and weather widgets.
4. **Tools** (done): USB pop-up and Files, TV info and speed test, app
   manager and debloat centre, data saver, TV-wide ad and tracker blocker,
   Froyer Browser.
5. **Watching** (done): exact-title opening, only services you have,
   on-device recommendations, Live tab with your own playlists. Programme
   guide still to come.
6. **Family and reach**: profiles with "Who's watching?" on every wake, Kids
   profiles with their own home, allowed apps, parent PIN, daily limit and
   bedtime, backup and restore, Hindi, reduce motion and spoken labels (done).
7. **Extras** (done): rename apps and colour tiles, test patterns, hidden
   engineering menus, remote button shortcuts.

Each step ships through in-app updates, so it can be tested on a real TV as it
lands.
