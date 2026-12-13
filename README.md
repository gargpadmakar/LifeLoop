# LifeLoop — Personal Commitment & Memory OS

**LifeLoop** is a calm, human-crafted personal commitment, follow-up, and life-memory Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase (Auth, Cloud Firestore, App Check, Firebase AI Logic)**, and **WorkManager**.

It helps you capture messy inputs in English, Hindi, or Hinglish—text, voice notes, screenshots, or PDFs—turn them into structured commitments with your confirmation, track what you owe others and what others owe you, draft polite follow-ups, coordinate in a shared Family Space, and query your personal history with grounded citations.

---

## Table of Contents

1. [Architecture Overview](#1-architecture-overview)
2. [Smart Capture & AI Grounding Pipeline](#2-smart-capture--ai-grounding-pipeline)
3. [Data Model & Security Boundaries](#3-data-model--security-boundaries)
4. [Complete User Guide — How to Use LifeLoop](#4-complete-user-guide--how-to-use-lifeloop)
5. [Adaptive Layouts & Multi-Theme Engine](#5-adaptive-layouts--multi-theme-engine)
6. [Tech Stack & Project Structure](#6-tech-stack--project-structure)
7. [Verification & Testing](#7-verification--testing)

---

## 1. Architecture Overview

LifeLoop follows **MVVM + Unidirectional Data Flow (UDF)** with strict authentication gating at the root (`MainActivity`), a single reactive `LifeLoopViewModel` scoped per signed-in `uid`, and clean separation across UI, AI, background scheduling, and repository persistence.

```mermaid
flowchart TB
    subgraph Entry["Android Entry & System Integrations"]
        MA["MainActivity\n(App Check + AuthStateListener + Intent/Share)"]
        SHARE["Android Share Sheet & Deep Links\n(lifeloop://, ACTION_SEND)"]
        WIDGET["LifeLoopSummaryWidgetProvider\n(Home Screen Summary Widget)"]
        BOOT["BootCompletedReceiver\n(Reschedule Reminders on Reboot)"]
    end

    subgraph AuthLayer["Authentication Layer"]
        AUTHUI["AuthScreen\n(Google Sign-In + Cancel Recovery)"]
        CREDMGR["Jetpack Credential Manager\n(GetSignInWithGoogleOption)"]
        FBAUTH["Firebase Authentication\n(Persisted Google Session)"]
    end

    subgraph UILayer["Jetpack Compose UI & Adaptive Shell"]
        THEME["6-Theme Engine\n(Midnight, Pure Light, Warm Sand, Forest, Ocean, Rose)"]
        SHELL["LifeLoopShell\n(BottomBar / NavRail / Sidebar)"]
        SCREENS["11 Feature Screens\n(Home, Inbox, Promises, Waiting, Follow-Up,\nTimeline, Memory, Briefing, Family, Settings, Appearance)"]
        CAPTURE["SmartCaptureModal &\nExtractionConfirmationSheet"]
    end

    subgraph StateLayer["State & Business Logic"]
        VM["LifeLoopViewModel\n(StateFlow + UiState<T> + Combine Sync)"]
        PREFS["ThemePreferencesStore\n(Jetpack DataStore)"]
        WSTORE["WidgetStateStore\n(SharedPreferences Snapshot & Reminder Cache)"]
        WM["WorkManager + ReminderScheduler\n(Lead Reminders & Daily Digest Worker)"]
    end

    subgraph DataAndAi["Cloud & AI Services"]
        REPO["LifeLoopRepository\n(Fail-fast UID + Server Timestamps)"]
        AI["LifeLoopAiService\n(Firebase AI Logic + Offline Fallbacks)"]
        FS[("Cloud Firestore\n(Named Database + Zero-Trust Rules)")]
        GEMINI[("Gemini via Firebase AI Logic\n(Schema-Validated JSON + Fallback Model)")]
    end

    MA -->|"user == null"| AUTHUI
    AUTHUI --> CREDMGR --> FBAUTH
    MA -->|"user != null (key = uid)"| SHELL
    SHARE --> MA --> VM

    THEME --> SHELL
    SHELL --> SCREENS
    SHELL --> CAPTURE
    SCREENS --> VM
    CAPTURE --> VM

    VM --> PREFS
    VM --> WSTORE
    VM --> WM
    VM --> REPO
    VM --> AI

    WSTORE --> WIDGET
    WSTORE --> BOOT --> WM
    REPO --> FS
    AI --> GEMINI
```

---

## 2. Smart Capture & AI Grounding Pipeline

LifeLoop **never** auto-saves AI guesses silently and **never** sends messages automatically. Every capture goes through a transparent confirmation step, and every Life Memory answer is grounded strictly in saved workspace records.

```mermaid
sequenceDiagram
    actor User
    participant Capture as SmartCaptureModal
    participant Media as Media / Voice Helper
    participant VM as LifeLoopViewModel
    participant AI as LifeLoopAiService
    participant Confirm as ExtractionConfirmationSheet
    participant Repo as LifeLoopRepository

    User->>Capture: Enter text, record voice, pick photo, or attach PDF
    Capture->>Media: Read bitmap / PDF bytes / M4A audio (Zero-permission Photo Picker)
    alt AI Processing Consent = ON
        Capture->>VM: analyzeCaptureWithAi(...)
        VM->>AI: extractCaptureFromInput(text, media, todayIso)
        AI-->>VM: ExtractedCaptureDraft (dateConfidence, ambiguityNote, duplicate check)
        VM-->>Confirm: Open Confirmation Sheet (pre-filled + editable)
        User->>Confirm: Verify / edit fields & tap Confirm Save
        Confirm->>Repo: Save to Promise / Waiting / Inbox / Memory / Timeline
    else Direct Save or AI Consent = OFF
        User->>Capture: Save directly to Life Inbox
        Capture->>Repo: addInboxItem(with duplicate normalization hash)
    end
```

---

## 3. Data Model & Security Boundaries

All personal records are strictly isolated under `/users/{userId}` and enforced by Cloud Firestore security rules. Shared workspaces live in `/familySpaces/{spaceId}` with explicit membership (`memberUids`) and email-based invitation workflows (`pendingInviteEmails`).

```mermaid
erDiagram
    USER_PROFILE ||--o{ INBOX_ITEM : owns
    USER_PROFILE ||--o{ PROMISE_ITEM : owns
    USER_PROFILE ||--o{ WAITING_ITEM : owns
    USER_PROFILE ||--o{ TIMELINE_EVENT : owns
    USER_PROFILE ||--o{ LIFE_MEMORY : owns
    USER_PROFILE ||--o{ DAILY_BRIEFING : owns
    FAMILY_SPACE ||--o{ SHARED_COMMITMENT : contains

    USER_PROFILE {
        string userId
        string themeId
        string themeMode
        boolean reducedMotion
        boolean notificationsEnabled
        boolean aiProcessingConsent
        int reminderLeadHours
        boolean recurringDigestEnabled
        string dailyBriefingTime
    }

    PROMISE_ITEM {
        string title
        string personName
        string direction "made_by_me | made_to_me"
        long dueDateMillis
        string priority "high | medium | low"
        string status "active | completed | overdue | deferred | cancelled"
        string amountText
        string recurrence "none | daily | weekly | monthly"
    }

    WAITING_ITEM {
        string title
        string ownerName
        string category "delivery | refund | bank_complaint | approval | document | repair | customer_response | repayment | other"
        long expectedDateMillis
        string status "pending | followed_up | received | overdue"
        string nextAction
        string recurrence
    }

    FAMILY_SPACE {
        string name
        string ownerUid
        list memberUids
        list memberEmails
        list pendingInviteEmails
    }
```

---

## 4. Complete User Guide — How to Use LifeLoop

### Getting Started & Session Persistence
1. Open **LifeLoop** and tap **Sign in with Google** to select your Google account.
2. **No repeated logins:** Your Firebase Authentication session is saved securely on your device across app restarts and reboots. You only sign in once unless you explicitly tap **Sign Out** in **Profile & Settings**.

### Home Dashboard
- View your personalized greeting, **Today's Overview**, active commitments, overdue alerts, pending **Waiting For** handoffs, and quick links to **Follow-Up Center** and **Family Space**.
- Tap **Smart Capture** (or the `+` action) from Home or Life Inbox anytime to log a new item.

### Smart Capture (Multimodal)
Capture anything in **English, Hindi, or Hinglish**:
- **Text:** Type naturally (e.g., *"Remind me to pay Aarav INR 2,500 by Friday"* or *"Kal courier refund check karna hai"*).
- **Voice Note:** Tap **Record Voice** (grants `RECORD_AUDIO` at runtime) to record and analyze speech.
- **Image / Screenshot:** Pick an image via Android's **Photo Picker** (requires no broad storage permissions).
- **PDF Document:** Attach a bill, ticket, or receipt PDF.
- **Android Share Sheet:** Share text, screenshots, or PDFs directly from WhatsApp, Gmail, or any app into **LifeLoop**.
- **Mandatory Confirmation:** When AI extracts a Promise, Waiting item, Memory, or Timeline event, LifeLoop opens the **Extraction Confirmation Sheet** showing the extracted person, amount, **Date Confidence** (`Exact`, `Estimated`, `Ambiguous`, `Missing`), any ambiguity warning, and duplicate inbox warnings so you always verify before saving.

### Life Inbox
- Filter by **Unread & Open**, **Processed**, or **Archived**, and narrow by category (`Task`, `Promise`, `Waiting`, `Memory`, `Idea`) or search text.
- Edit any captured item inline, archive/mark processed, or **promote** it directly into **Promise Tracker**, **Waiting For** (choosing its category), or **Life Memory**.

### Promise Tracker
- Track commitments **Made by me** and **Made to me**, with due dates, priority (`High`, `Medium`, `Low`), optional **Amount / Quantity**, **Recurrence** (`One-time`, `Daily`, `Weekly`, `Monthly`), and optional reminder times.
- Filter by **Active**, **Overdue**, **Deferred**, **Completed**, or **Cancelled**.
- Log manual follow-up interactions or jump directly to **Follow-Up Center** with the item pre-selected.

### Waiting For
- Track external dependencies across dedicated categories: **Delivery**, **Refund**, **Bank Complaint**, **Approval**, **Document**, **Repair**, **Response**, **Repayment**, and **Other**.
- Add a clear **Next Action**, record follow-up notes, mark **Received**, or open **Follow-Up Center**.

### Follow-Up Center
- Select any open Promise, pending Waiting item, or enter a custom topic.
- Generate polite, ready-to-send follow-up drafts in **English**, **Hindi (Devanagari)**, and **Hinglish**.
- Edit the draft, tap **Copy**, or open the **Android Share Sheet** to send via WhatsApp, SMS, or Email—and log the follow-up on the item. LifeLoop never sends messages without your manual action.

### Family Space
- Create a shared **Family Space** (e.g., *Home Logistics*) and invite household or team members by email.
- Invited members see pending invitations right at the top and can **Accept** or **Decline**.
- Collaborate on shared promises, tasks, and waiting items with real-time Firestore sync; owners can manage invites or delete spaces, and members can leave anytime.

### Life Memory & Grounded Q&A
- Store important facts, receipts, service dates, decisions, and pinned notes with tags.
- Use **Ask Life Memory** to ask questions like *"When did I service my car?"* or *"Who owes me money?"*.
- Answers cite exact saved record IDs and dates. If no saved record matches, LifeLoop clearly reports that no matching record was found (never hallucinating facts), and includes an offline keyword search fallback when AI is off or unavailable.

### Unified Timeline & Daily Briefing
- **Timeline:** Search and browse a unified, deduplicated chronological feed combining Timeline events, open Promises, and pending Waiting items.
- **Daily Briefing:** Generate an editorial morning briefing powered by Firebase AI Logic alongside live grounded sections (*Today's priorities*, *Overdue activities*, *Upcoming deadlines*, *People requiring follow-up*, *Pending responses*, and *Suggested next actions*).

### Notifications, Home Widget & Privacy Controls
- **Reminders & Daily Digest:** Configure reminder lead hours, daily briefing time, and recurring digest notifications in **Profile & Settings** (requests `POST_NOTIFICATIONS` on Android 13+).
- **Home Screen Widget:** Add the **LifeLoop** widget to see open promises, overdue counts, waiting items, unread inbox count, and your next focus headline—with one-tap launch into Home or Quick Capture.
- **Privacy & Ownership:** Toggle **AI Processing Consent** anytime, export your entire workspace as a **JSON** file, or permanently delete all account data from **Profile & Settings**.

---

## 5. Adaptive Layouts & Multi-Theme Engine

LifeLoop adapts cleanly across phones, foldables, tablets, and desktop windows:

| Window Width | Layout Class | Navigation Pattern |
|---|---|---|
| `< 600.dp` | `COMPACT` | Top bar shortcuts + 5-item Bottom Navigation Bar + More menu |
| `600.dp – 839.dp` | `MEDIUM` | Vertical Material 3 `NavigationRail` |
| `>= 840.dp` | `EXPANDED` | Full grouped Desktop Sidebar (`Workspace`, `Commitments`, `Knowledge & Sharing`) |

### Six Complete Semantic Themes
Open **Profile & Settings → Appearance** to switch themes with live preview:
1. **Midnight** — Deep navy & charcoal with restrained emerald accents
2. **Pure Light** — Crisp white neutral surfaces with subtle borders
3. **Warm Sand** — Calm warm cream with earthy accents
4. **Forest** — Deep natural forest tones with muted sage
5. **Ocean** — Cool slate-blue and crisp teal accents
6. **Rose** — Soft editorial mauve and warm rose surfaces

Every theme supports **Light**, **Dark**, and **System** appearance modes plus a **Reduced Motion** toggle, synced via both local **DataStore** and **Cloud Firestore**.

---

## 6. Tech Stack & Project Structure

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Authentication:** Firebase Auth + Jetpack Credential Manager (`GetSignInWithGoogleOption`)
- **Database & Security:** Cloud Firestore (named database) + Firebase App Check + `firestore.rules`
- **AI:** Firebase AI Logic (`gemini-4-hydrogen` primary, `gemini-3.5-flash-lite` fallback) with JSON schema enforcement
- **Background & System:** WorkManager (`LifeLoopReminderWorker`, `ReminderScheduler`), `BootCompletedReceiver`, App Shortcuts, `AppWidgetProvider`
- **Local Preferences:** Jetpack DataStore Preferences (`ThemePreferencesStore`) & `WidgetStateStore`

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # App Check init, AuthStateListener, Intent/Share routing
├── ai/LifeLoopAiService.kt          # Briefing, Smart Capture extraction, Follow-Ups, Memory Q&A + offline fallbacks
├── auth/                            # AuthScreen & Credential Manager Google Sign-In
├── capture/                         # MediaCaptureHelper (Photo Picker / PDF) & VoiceRecorderHelper
├── data/                            # Models, LifeLoopRepository, ThemePreferencesStore, WidgetStateStore, AppCheckHelper
├── notifications/                   # ReminderScheduler, LifeLoopReminderWorker, NotificationHelper, BootCompletedReceiver
├── ui/
│   ├── components/                  # Design system components + SmartCaptureSheets
│   ├── icons/                       # Consistent Lucide-style stroke icons
│   ├── navigation/                  # LifeLoopNavigation & responsive LifeLoopShell
│   ├── screens/                     # Home, Inbox, Promises, Waiting, FollowUp, Timeline, Memory, Briefing, Family, Settings, Appearance
│   └── theme/                       # 6 complete palettes, typography, shapes, tokens
├── viewmodel/LifeLoopViewModel.kt   # Reactive StateFlows, AI orchestration, Widget/Worker sync
└── widget/LifeLoopSummaryWidgetProvider.kt
```

---

## 7. Verification & Testing

- **Unit & Robolectric Tests:** `./gradlew :app:testDebugUnitTest` covers all 6 themes' WCAG contrast ratios, Promise/Waiting overdue & terminal state logic, normalized duplicate inbox detection, offline follow-up drafts, grounded Life Memory fallback citation/refusal behavior, WorkManager delay calculation, `WidgetStateStore` round-trips/sign-out clearing, and `ThemePreferencesStore` DataStore persistence.
- **Firestore Security Rules Tests:** `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js` validates owner isolation, cross-user denial, and Family Space membership/invite permissions.
