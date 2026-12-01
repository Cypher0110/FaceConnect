# FaceConnect

**Meet people, face to face.** FaceConnect is an Android social app where people create a profile with Face ID, find each other by name, by detailed filters, or by scanning a face with the camera — only if that person has chosen to be findable.

> **Status:** working prototype (v1.1). All data is stored on the phone; the cloud backend is the next milestone.

<!-- Add screenshots to docs/screenshots/ and they will show here -->
| Login | Sign-up with Face ID | Home & search | Profile |
|---|---|---|---|
| ![Login](docs/screenshots/login.png) | ![Sign-up](docs/screenshots/signup.png) | ![Home](docs/screenshots/home.png) | ![Profile](docs/screenshots/profile.png) |

---

## ✨ Features

**Face ID sign-up**
- Guided scan: front → turn right → turn left → blink 3 times
- Live quality checks: one face, distance, centering, lighting, head pose, blur
- Liveness challenge (head turns + blinks on one continuously tracked face)
- Consent shown before the camera opens; separate consent for personal information

**Find people**
- Search by first name or full name
- `@` → search usernames as you type
- `/` → add filter chips: surname, date of birth, age (e.g. `20-30`), gender, occupation, workplace, education, relationship, city, hometown, languages, interests — all filters combine
- **Lens:** point the camera at a face for ~3 seconds (rear or front camera, works at an angle) to find that person's profile — only people who opted in can be found

**Profiles**
- Wikipedia-style profile card with photo, status and every detail the user chose to fill in
- Links to Instagram, Facebook, LinkedIn, X, YouTube and website
- Like ❤️ and share profiles
- Edit profile and change profile picture (Android photo picker)

**Settings & privacy**
- Turn "find me by face" on/off at any time
- Permanently delete face data
- Privacy summary

---

## 🧠 How the face technology works

1. **On-device detection** — Google ML Kit finds the face and checks quality. Images never leave the phone.
2. **3D face mesh** — ML Kit Face Mesh produces 468 3D points per capture.
3. **Template** — sign-up stores three normalized 3D shapes (front ×3 averaged, right, left).
4. **Matching** — a lens scan (up to 12 captures) is aligned in 3D with each template using Procrustes alignment (Horn's quaternion method). The 25% of points that move most with expression (mouth, eyes) are ignored, and the median result is used. A match is returned only if it is within that person's own limit and clearly better than the next person.

> This geometric approach works well for small groups. For millions of users the plan is to move to deep-learning face embeddings (licensed provider such as AWS Rekognition, or a licensed self-hosted model) — see Roadmap.

---

## 🔐 Security & privacy

| Data | Protection |
|---|---|
| Face template | AES-256-GCM, key in Android Keystore (StrongBox when available), bound to the user ID |
| Scan images | Never stored — only the profile picture the user keeps |
| Passwords | PBKDF2-HMAC-SHA256 with per-user salt |
| Session | Encrypted with a Keystore key |
| Profile details | Shown only if the user fills them in, with explicit consent |

Liveness is an active/passive challenge, **not** certified Presentation Attack Detection.

---

## 🛠 Tech stack

Kotlin · Jetpack Compose · Material 3 · MVVM · Hilt · Room · CameraX · Google ML Kit (Face Detection, Face Mesh) · Coroutines/Flow · Retrofit (ready for backend)

```
app/src/main/java/com/faceconnect/app/
├── camera/        Face scan engine, 3D shape maths, camera preview
├── data/          Room database, repositories
├── domain/        Models and repository interfaces
├── di/            Hilt modules
├── navigation/    Screens and routes
├── network/       Retrofit API (backend, coming next)
├── presentation/  Screens: login, signup, home, profile, edit profile, settings, face capture
└── security/      Encryption, password hashing, session storage
```

---

## ▶️ Build & run

**Android Studio:** File → Open → select this folder → wait for Gradle sync → ▶ Run.

**Installable APK:** Build → Generate App Bundles or APKs → Generate APKs.
Output: `app/build/outputs/apk/debug/app-debug.apk`

Requirements: Android Studio (latest), JDK 17–21, a phone with Android 8.0+ and a front camera.

**GitHub Actions:** every push builds a debug APK automatically (Actions tab → latest run → *FaceConnect-debug-apk*).

---

## 🗺 Roadmap

- [x] Login, sign-up, home, profile
- [x] Face ID sign-up with liveness and encrypted 3D template
- [x] Lens face search
- [x] Name, @username and `/` filter search
- [x] Edit profile, likes, share, settings & privacy
- [ ] Cloud backend (FastAPI + PostgreSQL) so users on different phones can find each other
- [ ] Deep-learning face recognition at scale (AWS Rekognition or licensed model + vector index)
- [ ] Certified liveness (PAD)
- [ ] "Who found me" notifications, block & report, scan limits
- [ ] Google Play release

---

© 2026 FaceConnect. All rights reserved. See [LICENSE](LICENSE).
