# HoroCaliper (`horo-caliper`) — Bespoke Commercial Google Play Specification

- **Global Portfolio Number:** App #14 of 150 (Wave 1 · Position #14/30)
- **Package ID:** `com.northfield.horocaliper`
- **Google Play Title (`<= 30` chars):** `HoroCaliper: Watch Case Gauge`
- **Cluster & Pillar:** `B2` — Collector, Vintage, Numismatic, Horology & Thrift Appraisal Studios (Pillar B — Multimodal AI Scanner, Vision, Audio & Document Studios)
- **Research Rubric Score:** **93/100**
- **Firebase Blaze Project:** `fleet-02-maani`
- **Identity Platform Auth Tenant ID (`FIREBASE_TENANT_ID`):** `horo-caliper-0a4rx`
- **Named Cloud Firestore Database ID (`FIRESTORE_DATABASE_ID`):** `horo-caliper`
- **Privacy Policy URL:** `https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#horo-caliper`

---

## 1. Market Research & Competitor Gap Evidence
- **Value Proposition:** Precision lug caliper, hallmarks & watch vault.
- **Competitor Gap Verified:** Watch enthusiasts complain that existing watch apps either lock simple case identification behind $7/week paywalls or fail completely on vintage Swiss/Japanese pieces because they lack lug-to-lug proportion tools, movement caliber reference tables, and hallmark decoders.
- **Primary ASO Keyword:** `watch case caliper`
- **Secondary ASO Keywords:** `vintage watch hallmark`, `lug to lug measure`, `watch collection vault`

## 2. Strictly Bespoke UX & Visual Identity (ZERO Starter Templates Allowed)
- **UX Navigation Paradigm (Build Ground-Up):** **Split-Pane Vernier Caliper & Vault Drawer**
- **Design Archetype:** Tactile Instrument
- **Verified Light/Dark Brand Palette (`>= 4.5:1` WCAG Contrast):**
  - Light Surface: `#F4F6F9` · Dark Surface: `#0B0E14`
  - Primary Accent: `#B8862D` · Secondary Accent: `#3A6EA5`
- **Typography Pairing:** Instrument Serif + IBM Plex Mono (use `fontFeatureSettings = "tnum"` on all numeric metrics/calculators).
- **Signature Custom Compose `Canvas` / Interactive Control:** Dual-jaw Compose Canvas Vernier Caliper Overlay with sub-millimeter pinch-zoom lock, tick-by-tick haptic detents, and wrist-fit proportion arc
- **Native Android Superpower:** Dynamic App Shortcuts ("Measure Lug Width", "Log Accuracy Drift") & Jetpack Glance Watch-Rotation Widget
- **Permissions Policy:** `android.permission.CAMERA`

## 3. Core Pure-Kotlin Domain Engine
Reference-object calibrated (credit card / coin / known strap width) optical vernier caliper calculating exact case diameter, lug-to-lug, lug width, and thickness-to-diameter wrist-fit ratio, paired with an offline Swiss/French/UK precious-metal hallmark & vintage movement caliber lookup database.

## 4. Two-Tier Commercial Value & Monetization (Google Play Billing Library v8)

### Generous Free Tier (100% Offline-Capable, Zero Forced Login, Zero Ads)
- 100% offline optical lug-to-lug & lug-width vernier caliper calibrated against any standard ISO card
- Offline Swiss/UK/French gold & silver watch-case hallmark chart and serial-year estimator
- Personal Watch Box vault tracking caliber, beat rate, accuracy drift, and service intervals
- Instant plain-text & CSV spec card export for forums and watch-meet trades

### High-Converting Paid Pro Tier (`com.android.billingclient:billing-ktx:8.0.0`)
- **Play Billing Product IDs & Pricing:**
  - Monthly Subscription (`horocaliper_pro_monthly`): `$4.99/mo`
  - Annual Subscription (`horocaliper_pro_yearly`): `$29.99/yr` *(highlighted best-value plan)*
  - Lifetime One-Time Unlock (`horocaliper_pro_lifetime`): `$59.99`
- **Pro Features:**
- Gemini 2.5 Flash dial, movement bridge, and precious-metal hallmark photo identifier
- Encrypted multi-device Watch Box & service-history sync via Firebase Auth + Cloud Firestore
- Insurance-grade collector PDF dossier with calibrated caliper overlay, serial provenance, and service log
- Watch-box analytics & accuracy drift comparison matrix across mechanical calibers
- **Firebase AI Logic (`com.google.firebase:firebase-ai` -> `gemini-2.5-flash`):**
  Gemini 2.5 Flash dial, caseback & inner-crown hallmark analyzer: reads tiny movement caliber engravings, serial-year ranges, and caseback assay stamps from macro photos into structured provenance JSON.
  *(Must support deterministic offline/CI preview fallback when `google-services.json` is absent in untrusted PR CI or device is offline, and live `Firebase.ai.generativeModel("gemini-2.5-flash")` when `google-services.json` is present!)*
- **Multi-Device Cloud Sync (Identity Platform Tenant + Named Firestore DB):**
  - Tenant-scoped `FirebaseAuth`: `FirebaseAuth.getInstance().apply { tenantId = BuildConfig.FIREBASE_TENANT_ID }` + Google Credential Manager sign-in (strictly optional in Settings/Sync — never block cold start!).
  - Named `FirebaseFirestore`: `FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)` syncing owner-scoped collections (`timepieces`, `service_logs`, `wrist_fit_profiles`, `watch_box_exports`) under `/users/{uid}/records/<collection>/items/{docId}`, `/users/{uid}/backups/{docId}`, `/users/{uid}/preferences/{docId}`, and `/users/{uid}/ai_history/{docId}`.

## 5. Required Skills for This App's Dedicated Builder Chat
- `android-design-craft`
- `ui-ux-craft`
- `firebase-ai-logic-basics`
- `firebase-auth-basics`
- `firestore-rules-author`
- `app-security-audit`
- `android-qa-testing`
- `release-readiness-gate`

## 6. Mandatory Maestro KVM E2E Flows
- `.maestro/01-calibrated-lug-caliper-measurement.yaml`
- `.maestro/02-hallmark-decoder-and-watchbox-entry.yaml`
- `.maestro/03-pro-ai-caseback-scan-and-insurance-pdf.yaml`
