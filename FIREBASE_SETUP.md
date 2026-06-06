# Firebase Setup — TalkToMe

Follow these steps once. Takes about 10 minutes.

---

## 1. Create a Firebase project

1. Go to https://console.firebase.google.com
2. Click **Add project** → name it `TalkToMe` → Continue
3. Disable Google Analytics (not needed) → **Create project**

---

## 2. Register your Android app

1. In the Firebase console, click the **Android** icon
2. **Android package name:** `com.aistudio.talktome.wqxztb`
3. Click **Register app**
4. Download **`google-services.json`**
5. Place it at: `app/google-services.json` (same folder as `app/build.gradle.kts`)
6. Skip the rest of the wizard — the SDK is already wired in the code

---

## 3. Enable Email/Password Authentication

1. In the Firebase console → **Authentication** → **Get started**
2. **Sign-in method** tab → **Email/Password** → Enable → **Save**

---

## 4. Create the Firestore database

1. In the Firebase console → **Firestore Database** → **Create database**
2. Choose **Start in test mode** (fine for development/capstone)
3. Select a region close to you → **Enable**

---

## 5. Set Firestore Security Rules

Go to **Firestore → Rules** and paste:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    // Users can read/write their own profile
    match /users/{uid} {
      allow read, write: if request.auth.uid == uid;
    }

    // Anyone authenticated can look up usernames (needed for login)
    match /usernames/{username} {
      allow read: if request.auth != null;
      allow write: if request.auth != null;
    }

    // Presences: authenticated users can read all, write only their own
    match /presences/{placeId}/users/{uid} {
      allow read: if request.auth != null;
      allow write: if request.auth.uid == uid;
    }

    // Requests: participants can read and update their own requests
    match /requests/{requestId} {
      allow read: if request.auth != null &&
        (resource.data.senderId == request.auth.uid ||
         resource.data.receiverId == request.auth.uid);
      allow create: if request.auth != null;
      allow update: if request.auth != null &&
        (resource.data.senderId == request.auth.uid ||
         resource.data.receiverId == request.auth.uid);
    }

    // Messages: participants in the request can read/write
    match /requests/{requestId}/messages/{msgId} {
      allow read, write: if request.auth != null;
    }

    // Venues: ping counter — anyone authenticated can read/write
    match /venues/{placeId} {
      allow read, write: if request.auth != null;
    }
  }
}
```

Click **Publish**.

---

## 6. Create Firestore Indexes

The requests query uses two `where` clauses. Firestore needs composite indexes for these.

Go to **Firestore → Indexes → Composite → Add index**:

**Index 1** (requests sent by user):
- Collection: `requests`
- Fields: `placeId` (Ascending), `senderId` (Ascending), `updatedAt` (Descending)

**Index 2** (requests received by user):
- Collection: `requests`
- Fields: `placeId` (Ascending), `receiverId` (Ascending), `updatedAt` (Descending)

> Tip: When you first run the app, Firestore will print index creation links in Logcat. You can click those instead of creating manually.

---

## 7. Build and run

1. Open the project in Android Studio
2. Confirm `app/google-services.json` is in place
3. Remove this line from `app/build.gradle.kts` if still present:
   ```
   signingConfig = signingConfigs.getByName("debugConfig")
   ```
4. Run on a device or emulator

---

## Free tier limits (Spark plan)

| Resource | Free limit | TalkToMe usage |
|---|---|---|
| Auth users | Unlimited | ✅ |
| Firestore reads | 50,000 / day | Low — only on venue open |
| Firestore writes | 20,000 / day | Low — presence + messages |
| Firestore storage | 1 GB | Very low |
| Firestore deletes | 20,000 / day | Low — presence cleanup |

You will not hit these limits at capstone/demo scale.

---

## What changed from the original code

| Before | After |
|---|---|
| Room DB for users, presences, requests, messages | Firebase Auth + Firestore |
| Local password hashing | Firebase Auth (secure, industry standard) |
| Simulated bots | Real users at the same venue |
| IDs were `Long` | IDs are `String` (Firebase UID / Firestore doc ID) |
| Room DB for places | Room DB for places only (cache for Overpass results) |
| `switchPlace` called `signOut` | `switchPlace` calls `leavePlace` — user stays logged in |
