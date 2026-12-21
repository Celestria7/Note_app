# English Mastery — Android Learning Platform

A native Android English learning application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room (SQLite)**, **DataStore**, and **Android TextToSpeech**.

> **Backend & AI Notice:** Because Firebase setup was declined during project initialization, this build runs completely offline on a local **Room SQLite** database with zero paid services and zero embedded API keys. Every **AI Tutor** feature routes through a single `AiRepository` interface backed by `LocalSampleAiRepository`, returning clearly labeled **sample responses**. To enable live Gemini responses and cloud sync later, enable Firebase setup in AI Studio and connect `Firebase.ai` (Firebase AI Logic) and Cloud Firestore.

## Architecture & Tech Stack
- **UI:** Jetpack Compose + Material 3, Modern Oxford light/dark themes, custom bundled fonts (`Fraunces`, `Plus Jakarta Sans`, `JetBrains Mono`), adaptive `NavigationBar` (phones) / `NavigationRail` (tablets).
- **State:** MVVM (`AppViewModel`, `AdminViewModel`) with `StateFlow` and `collectAsStateWithLifecycle`.
- **Database:** Room 2.7 (`english_mastery.db`) with 15 normalized entities (users, courses, lessons, enrollments, lessonProgress, quizzes, questions, quizAttempts, vocabulary, savedVocabulary, bookmarks, achievements, notifications, learningActivities, writingSubmissions).
- **Preferences:** DataStore Preferences for persistent active session ID and theme mode (`SYSTEM` / `LIGHT` / `DARK`).
- **Audio:** Native on-device Android `TextToSpeech` with adjustable playback speed (`0.75×`, `1.0×`, `1.25×`).

## Security & Role-Based Access Control (RBAC)
- Passwords are **never** stored in plain text; `SecurityHelper` uses cryptographically random 16-byte salts with `PBKDF2WithHmacSHA256` (12,000 iterations) and constant-time comparison.
- Public registration **always** assigns `STUDENT`; profile updates cannot escalate roles, modify active flags, or edit streaks.
- Quiz scores are calculated inside `LearningRepository.submitAndGradeQuiz(...)` against stored questions and saved as immutable `quiz_attempts` rows (`OnConflictStrategy.ABORT`).
- Every admin operation in `AdminRepository` enforces `SecurityHelper.requireAdmin(...)`, and `AdminDashboardScreen` adds a matching UI guard.

## Seeded Local Admin Account
For reviewing the Administrator Console locally:
- **Email:** `admin@englishmastery.app`
- **Password:** `Admin@123` (salted and hashed on first seed)

## Features Implemented
- **Authentication:** Sign In, Student Registration (with CEFR level & goals), Local Password Reset, persistent sessions, logout confirmation.
- **Student Dashboard:** Real DB mastery ring, daily streak, avg quiz score, study time, saved words count, skill breakdown chart, achievements, recommended next lessons, and activity feed.
- **CEFR Curriculum (A1–C2):** Courses and lessons across Grammar, Vocabulary, Reading, Writing, Listening (with TTS), and Speaking, plus global search, filters, enrollment progress, bookmarks, and writing practice submissions.
- **Assessment System:** Unofficial CEFR Placement Check + skill quizzes supporting Multiple Choice, True/False, Fill in the Blank, Matching, Word Ordering, Error Correction, Translation, and Reading Comprehension, with timer, question nav, submission confirmation, and immutable attempt history.
- **Vocabulary Vault:** IPA pronunciation, Arabic translations, examples, synonyms, antonyms, word families, TTS playback, personal saved list, and interactive flashcard trainer.
- **English Tutor (Offline Sample Mode):** Grammar correction, vocabulary assistant, 6-scenario conversation practice, writing rubric review, and personalized study plan — all routed through `AiRepository` with clear Firebase notices.
- **Admin Console:** Live DB overview analytics, user search/enable/disable/delete, and CRUD for courses, lessons, questions, and vocabulary with confirmation dialogs.

## Testing
Run JVM unit tests with:
```bash
./gradlew :app:testDebugUnitTest
```
