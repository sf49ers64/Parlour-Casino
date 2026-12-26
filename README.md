# Parlour - Casino

Six classic casino table games for Android and the web, played for fun with play chips. Take a seat at a green baize table in an old-fashioned parlour, pick your host, and try your hand at Blackjack, Texas Hold'em, Video Poker, Roulette, Baccarat and Classic Slots.

[**▶ Play in your browser**](https://sf49ers64.github.io/Parlour-Casino/) · [**⬇ Download the latest APK**](https://github.com/sf49ers64/Parlour-Casino/releases/latest)

Android app requires Android 7.0 or later.

> **Play chips only.** There is no real money anywhere in Parlour - Casino: no purchases, no payouts, no betting on anything real. If you run low, a free rebuy tops you up.

---

## The games

| Game | Style | At the table |
|------|-------|--------------|
| **Blackjack** | Classic 21 | 6-deck shoe. Hit, stand, double and split pairs; Blackjack pays 3:2. |
| **Texas Hold'em** | Heads-up poker | You against your host across pre-flop, flop, turn and river. |
| **Video Poker** | Jacks or Better | 9/6 full-pay table. Hold your best cards and draw for a Royal Flush. |
| **Roulette** | European & American | Switch between single-zero and double-zero wheels, stack chips and spin. Straight-up pays 35:1. |
| **Baccarat** | Punto Banco | Back the Player, the Banker or a Tie, with the official third-card rules and a scoreboard road. |
| **Classic Slots** | Three-reel brass | Spin for sevens, diamonds and bells, with jackpots up to 50×. |

Each game has a rulebook in the app explaining how to play and what everything pays.

## Your hosts

Every table is run by one of three hosts. Your host sets the stakes and how well they play poker, so choosing a host is choosing how big the game is.

| Host | Who they are | Stakes (chips) | Poker AI |
|------|--------------|----------------|----------|
| **Capt. Redbeard** | Jovial riverboat dealer | Parlour: 10 to 100 | Novice |
| **Lady Evelyn** | Grand salon hostess | Salon: 25 to 250 | Club |
| **Prof. Barnaby** | Probability scholar | High Roller: 100 to 1,000 | Master |

Switch hosts in one tap from the main page, which also shows your win/loss record against each of them. You can switch from the table menu mid-game too.

## Features

- **Real table feel.** A deck on the felt riffle-shuffles before a fresh deal; cards fly out of the shoe face-down and flip over as they land. Blackjack and Baccarat shuffle when the shoe runs low, Hold'em and Video Poker every hand.
- **A bankroll that carries over.** You start with 2,500 chips, and your balance is saved between games. Tap the chip counter for a free 1,000-chip rebuy.
- **Records kept.** Wins, losses and pushes for each game this session, plus a lifetime record against each host.
- **Table talk.** Your host comments on the action. Turn banter off if you'd rather play in peace.
- **Make it yours.** Four table finishes (Emerald Baize, Crimson Velvet, Admiralty Navy, Walnut Study), a four-colour poker deck, haptics, and two music tracks (Evening Waltz, Fireside Ragtime) with separate music and sound-effect controls.
- **No ads, no account, no internet needed.**

## Installing

1. Download `Parlour-Casino-vX.Y.apk` from the [latest release](https://github.com/sf49ers64/Parlour-Casino/releases/latest).
2. Open it on your device. If Android asks, allow your browser or file manager to install unknown apps.

New releases install over the old one and keep your chips, records and settings.

## Built with AI

Parlour - Casino was made with the help of AI, and I'd rather say so plainly:

- **Gemini** (Google AI Studio) generated the original app's code: the game engines, the interface and the hosts' dialogue.
- **Claude** (Anthropic) reviewed the code, made the changes listed under "What's new in 7.1", and set up the automatic release workflow and this README.
- **sf49ers64** came up with the idea, directed the work, tested the app on real devices and decides what ships.

## Building from source

Built with Kotlin and Jetpack Compose. You'll need JDK 21 and the Android SDK (platform 36.1).

```sh
export KEYSTORE_PATH=/path/to/your-key.jks   # defaults to my-upload-key.jks in the project root
export STORE_PASSWORD=...
export KEY_PASSWORD=...
./gradlew assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. The signing key (alias `upload`) isn't kept in this repository; create your own with `keytool` or Android Studio. Unit tests run with `./gradlew testDebugUnitTest`.

## Publishing a release

Releases are built and published automatically by GitHub Actions:

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Push to `main`.

About five minutes later, a release called `v<versionName>` appears with the signed APK attached. Pushes that don't change the version are skipped. You can also start a build from the **Actions** tab with **Run workflow**.

The workflow runs the unit tests, then signs the APK with the key in the `RELEASE_KEYSTORE_BASE64` and `RELEASE_KEYSTORE_PASSWORD` repository secrets, so releases install as updates over existing copies.

## What's new in 7.1

- **Hosts run the tables.** Stakes and Poker AI are now set by your host instead of separately.
- **Host panel on the main page** with your host's stakes, Poker AI, your saved record against them, and a one-tap switcher.
- **Shuffle and deal animations** on every card table, with sounds timed to match.
- **Bottom menu tucks away** while you scroll and comes back when you scroll up.
- **Tidier main page:** a cleaner banner, more detailed game pictures and evenly lined-up game cards.
- Renamed to **Parlour** - Casino throughout.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
