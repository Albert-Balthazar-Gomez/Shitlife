# ShitLife — Offline Android Life Simulator

**ShitLife** is a native Android life simulator built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, and **DataStore**. It runs 100% offline with zero network calls and drives **all game content from one single JSON file**: `app/src/main/assets/shitlife_data.json`.

## Architecture Overview

- **Single-File Content Engine (`app/src/main/assets/shitlife_data.json`)**: Contains all names, 18 nations with real currencies/FX rates/cost-of-living/tax models, traits, stats configs, education paths, 39+ careers, diseases, items, assets, 30 crimes/heists, 4 crime syndicates, syndicate ops, black market goods, prison gangs, 14 After Dark (18+) actions, political offices, businesses/CEO startups, attic heirlooms, fame studio bookings, pets, relationship interactions (including Make Love & Impregnation), 46+ activities, 255+ events, death causes, and 30 achievements. No game content is hardcoded in Kotlin.
- **Deterministic Seeded RNG (`SeededRng.kt`)**: SplitMix64 PRNG with persisted step counter (`seed` + `rngStep`) so identical seeds and choices reproduce identical runs.
- **Simulation Core (`LifeEngine.kt`, `LifeActionEngine.kt`, `UnderworldAndAfterDarkEngine.kt`, `BitLifePremiumEngine.kt`, `ConditionEvaluator.kt`, `EffectApplier.kt`)**: Handles the yearly `ageUp()` loop, nation-accurate FX/cost-of-living/tax/child-cost cashflow, Make Love & Hookup impregnation, Free God Mode, Free 10-Year Time Machine, Royalty, Politics, Business CEO, Landlord Expansion, Fame Studio, Licenses, Martial Arts, Attic Heirlooms, Underworld syndicates/prison, and dynasty continuation.
- **Offline Persistence**:
  - **Room (`ShitLifeDatabase`)**: Autosaves the active life slot on every age-up and action, plus stores completed runs in the local Hall of Fame leaderboard.
  - **DataStore (`SettingsRepository`)**: Stores dark mode, haptics, sound effects, and After Dark (18+) toggle preferences.

## Single JSON Schema (`app/src/main/assets/shitlife_data.json`)

| Top-Level Key | Description |
| :--- | :--- |
| `meta` | Game metadata, genders, orientations, races, wealth tiers, special talents, religions, political affiliations, majors, extracurriculars, simulated stocks, crypto tickers, and bucket list goals. |
| `names` | `first` (`male`, `female`, `neutral`) and `last` name pools. |
| `countries` | 18 nations with `currency`, `symbol`, `fx_rate`, `salary_scale`, `cost_of_living`, `monthly_living_cost_usd`, `child_cost_yearly_usd`, `tax_rate`, `healthcare_cost`, `college_cost`, `monarchy`, `royal_titles`, and `laws`. |
| `traits` | Character traits with starting `effects`. |
| `stats_config` | Min/max bounds, default ranges, yearly drift, and old-age decay rates for `health`, `happiness`, `smarts`, `looks`, `karma`, `fame`, `stress`, `energy`. |
| `education` | Education tiers (Elementary through Medical/Law School) with `level`, `duration`, `tuition`, `requirements`, and `effects`. |
| `careers` | 39+ careers (including Underworld & After Dark tracks) with `tier`, `part_time`, `requirements`, `salary_curve`, `promotion_path`, and `performance_decay`. |
| `diseases` | 45+ illnesses, injuries, mental health conditions, STDs, addictions, and critical diseases with `age_min`, `age_max`, `lethality`, `treat_cost`, `cure_chance`, and yearly `effects`. |
| `items` | 55+ shoppable items with `price`, `type`, and instant `effects`. |
| `assets` | 24+ vehicles, real estate properties (with Landlord rent-out & renovation), boats, jets, and luxury assets with `price`, `depreciation`, `upkeep`, `rent_monthly`, `mortgage_eligible`, and `insurance_yearly`. |
| `crimes` | 30+ petty crimes and high-stakes heists with `severity`, `jail_years`, `fine`, `payout_min`, `payout_max`, `base_success`, and `requirements`. |
| `syndicates` | 4 crime syndicates with 5-tier rank ladders, yearly `cut_curve`, and `join_requirements`. |
| `syndicate_missions` | 8 repeatable underworld operations with rank gates, payouts, standing gain, and police Heat gain. |
| `black_market` | 12 shady black market goods with `price`, undercover `sting_chance`, `heat_delta`, and `effects`. |
| `prison_gangs` | 3 prison yard gangs offering incarceration perks (health, appeal odds, or contraband income). |
| `after_dark_actions` | 14 cheeky 18+ text-based romance, nightlife, scandal, and creator actions with cost/payout, protection-scaled STD/pregnancy risk, cheating drama, and flavor outcomes. |
| `political_offices` | 4 elected offices (School Board through Prime Minister/President) with campaign costs, salaries, term lengths, and approval ratings. |
| `businesses` | 6 CEO startup industries with startup capital, operating costs, margins, volatility, staff/marketing upgrades, and exits. |
| `heirlooms` | 10 collectible attic heirlooms with rarity and resale values. |
| `fame_actions` | 6 celebrity bookings (Books, Commercials, Talk Shows, World Tours, Fragrance Lines) with talent bonuses. |
| `pets` | 24+ pets across `dog`, `cat`, `fish`, `bird`, `reptile`, and `exotic` species. |
| `relationships` | 15+ NPC interaction types (`talk`, `gift`, `make_love`, `insult`, `prank`, `ask_money`, `propose`, `break_up`, `divorce`, `have_child`, `adopt`, `disown`, etc.). |
| `activities` | 46+ activities across Mind & Body, Medical, Fertility Clinic, Beauty, Social, Social Media, Licenses, Lessons, Gambling, Travel, Karma, and Attic Heirloom Hunt. |
| `events` | 255+ age-gated, condition-filtered, weighted narrative events (including Underworld, Syndicate, Prison, and 18+ After Dark drama) with multi-choice outcomes and optional `next_event` chaining. |
| `death_causes` | 18+ condition-evaluated causes of death. |
| `achievements` | 30+ condition-evaluated trophies. |

## How to Add Content Without Touching Kotlin

### Adding a New Event
Append an object to the `"events"` array in `app/src/main/assets/shitlife_data.json`:

```json
{
  "id": "ev_custom_01",
  "age_min": 18,
  "age_max": 65,
  "weight": 3,
  "conditions": { "has_job": true, "min_money": 500 },
  "title": "Suspicious Office Lottery Pool",
  "body": "Accounting is collecting $20 for a group lottery ticket.",
  "choices": [
    {
      "text": "Chip in $20",
      "effects": { "money": -20, "happiness": 4, "relationship": { "coworker": 8 } },
      "requirements": { "min_money": 20 },
      "next_event": null
    },
    {
      "text": "Pass and judge them silently",
      "effects": { "smarts": 2, "relationship": { "coworker": -5 } },
      "requirements": {},
      "next_event": null
    }
  ]
}
```

### Supported Effect Schema Fields
Every choice, trait, item, activity, disease, or interaction `effects` object supports:
- Numeric stat deltas: `health`, `happiness`, `smarts`, `looks`, `money`, `karma`, `fame`, `stress`, `energy`, `grades`, `job_performance`, `jail_years`
- Relationship deltas: `"relationship": { "mother": -10, "partner": 15 }`
- Statuses: `"status_add": ["pregnant"]`, `"status_remove": ["criminal_record"]`
- Diseases: `"disease_add": "flu"`, `"disease_cure": "any"`
- Careers: `"job_change": "cashier"` (or `"unemployed"` / `"retired"`)
- Custom log entry: `"log_text": "Custom chronicle message."`

### Adding a New Career, Crime, Disease, Item, Asset, or Pet
Simply add a JSON entry to `"careers"`, `"crimes"`, `"diseases"`, `"items"`, `"assets"`, or `"pets"` following the existing object structure. The UI, eligibility checks, and yearly simulation engine pick it up automatically at launch.

## Building & Testing

```bash
# Build Debug APK
./gradlew assembleDebug
# (Or `gradle assembleDebug` when using a system Gradle installation)

# Run Unit & Robolectric Tests
./gradlew :app:testDebugUnitTest
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
