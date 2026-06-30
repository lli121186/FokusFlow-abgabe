# FokusFlow Android App

Eine Android-App für die FokusFlow Produktivitätsplattform, die das gleiche Funktionen wie die heute-Übersicht mit modernen Push-Benachrichtigungen bietet.

## Funktionalitäten

### ✅ Implementiert
- **Heute-Übersicht**: Zeigt alle wichtigen Informationen für den aktuellen Tag an
- **Tagesziele-Verwaltung**: Erstellen, bearbeiten, markieren und bewerten von Tageszielen
- **Fokusblöcke**: Anzeige des aktuellen Fokusblocks mit Details
- **Reflexionen**: Tägliche Reflexionen mit Bewertungen und Notizen
- **Tagesbewertung**: Durchschnittswert aller Reflexionen eines Tages
- **Push-Benachrichtigungen**: Firebase Cloud Messaging (FCM) Integration
  - Zielübertragun en (Goal Achievements)
  - Tägliche Erinnerungen (Reminders)
  - Tagesübersichten (Daily Summaries)
- **Authentifizierung**: JWT Token-basierte Authentifizierung
- **Datenfluss**: Retrofit-basierte API-Kommunikation mit React-Flow Patterns

## Architektur

### Schichten

```
┌─────────────────────────────────┐
│      UI Layer (Compose)         │
├─────────────────────────────────┤
│   ViewModels & State Management │
├─────────────────────────────────┤
│   Repository Pattern            │
├─────────────────────────────────┤
│   Local & Remote Data Sources   │
├─────────────────────────────────┤
│   Services & Interceptors       │
└─────────────────────────────────┘
```

### Technologie-Stack

- **UI**: Jetpack Compose (deklarativ, modular)
- **State Management**: ViewModel + StateFlow
- **Networking**: Retrofit + OkHttp
- **Authentifizierung**: JWT Token + DataStore
- **Push Notifications**: Firebase Cloud Messaging (FCM)
- **Dependency Injection**: Koin
- **Kotlin Coroutines**: Asynchrone Programmierung
- **Kotlin 17 + Android 34**

## Projektstruktur

```
fokusflow-android/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── kotlin/com/fokusflow/app/
│   │   │   │   ├── MainActivity.kt
│   │   │   │   ├── FokusFlowApp.kt
│   │   │   │   ├── data/
│   │   │   │   │   ├── local/          # Local data sources (DataStore, Token Manager)
│   │   │   │   │   ├── remote/         # API Services (Retrofit)
│   │   │   │   │   └── repository/     # Repository pattern (Data access)
│   │   │   │   ├── domain/
│   │   │   │   │   └── models/         # Data models
│   │   │   │   ├── ui/
│   │   │   │   │   ├── screens/        # Compose Screens
│   │   │   │   │   ├── theme/          # UI Theme
│   │   │   │   │   └── viewmodels/     # ViewModels
│   │   │   │   ├── notifications/      # FCM handling
│   │   │   │   └── di/                 # Dependency Injection (Koin)
│   │   │   ├── res/                    # Resources
│   │   │   └── AndroidManifest.xml
│   │   └── test/                       # Tests
│   ├── build.gradle.kts                # App dependencies
│   ├── google-services.json            # Firebase config
│   └── proguard-rules.pro
├── build.gradle.kts                    # Root build config
└── settings.gradle.kts                 # Project settings
```

## Installation & Setup

### Voraussetzungen
- Android Studio Arctic Fox oder höher
- JDK 17+
- Android API 34
- Firebase Project

### Schritt 1: Firebase Setup

1. Firebase Project auf [firebase.google.com](https://firebase.google.com) erstellen
2. Android App zum Project hinzufügen
3. `google-services.json` in `app/` Ordner kopieren

### Schritt 2: Backend-URL konfigurieren

In `app/src/main/kotlin/com/fokusflow/app/di/modules.kt`:
```kotlin
const val BASE_URL = "https://your-backend-url/"
```

### Schritt 3: Build und Run

```bash
# Im fokusflow-android Verzeichnis:
./gradlew build
./gradlew installDebug  # Android Gerät muss verbunden sein
```

Oder einfach in Android Studio: **Run** → **Run 'app'**

## API Integration

Die App kommuniziert mit folgenden Backends:

### Focus Service
```
GET /api/v1/focus-blocks/today           # Heutige Fokusblöcke
GET /api/v1/focus-blocks/current         # Aktueller Fokusblock
POST /api/v1/focus-blocks                # Fokusblock erstellen
PUT /api/v1/focus-blocks/{id}            # Fokusblock aktualisieren
```

### Goals Service
```
GET /api/v1/goals/daily                  # Tagesziele
POST /api/v1/goals                       # Ziel erstellen
PUT /api/v1/goals/{id}                   # Ziel aktualisieren
PUT /api/v1/goals/{id}/score            # Ziel bewerten
```

### Reflections Service
```
GET /api/v1/reflections/today            # Heutige Reflexionen
POST /api/v1/reflections                 # Reflexion erstellen
GET /api/v1/reflections/summary          # Tagesbewertung
```

### Preferences Service
```
GET /api/v1/preferences/me               # Meine Einstellungen
PUT /api/v1/preferences                  # Einstellungen aktualisieren
```

### Notification Service
```
POST /api/v1/notifications/fcm-token     # FCM Token registrieren
GET /api/v1/notifications                # Benachrichtigungen abrufen
PUT /api/v1/notifications/{id}/read      # Benachrichtigung als gelesen markieren
```

### Auth Service
```
POST /api/v1/auth/login                  # Login
POST /api/v1/auth/register               # Registrierung
POST /api/v1/auth/refresh                # Token erneuern
POST /api/v1/auth/logout                 # Logout
```

## Push Notifications (FCM)

### Backend Push senden

```bash
curl -X POST https://fcm.googleapis.com/v1/projects/YOUR_PROJECT_ID/messages:send \
  -H "Authorization: Bearer ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "message": {
      "token": "DEVICE_FCM_TOKEN",
      "notification": {
        "title": "Ziel erreicht!",
        "body": "Glückwunsch zum Ziel: Fokus 1 Stunde"
      },
      "data": {
        "type": "goal_achieved",
        "goal_id": "goal-123",
        "notification_id": "notif-456"
      }
    }
  }'
```

### Notification Types

1. **goal_achieved**: Ziel wurde erreicht
2. **reminder**: Tägliche Erinnerung/Fokusblock
3. **daily_summary**: Tagesübersicht

## Authentifizierung

Die App verwendet JWT Token für die Authentifizierung:

1. **Login**: Benutzer gibt Email und Passwort ein
2. **Token Erhalt**: Backend gibt AccessToken und RefreshToken zurück
3. **Token Speicher**: AccessToken wird lokal in DataStore gespeichert
4. **API Requests**: Token wird in Authorization Header hinzugefügt
5. **Token Erneuerung**: Automatische Erneuerung via RefreshToken

## Testing

```bash
# Unit Tests
./gradlew test

# Instrumented Tests
./gradlew connectedAndroidTest
```

## Debugging

### Logs anzeigen
```bash
adb logcat | grep "FokusFlow"
```

### Network-Requests debuggen
Die App nutzt OkHttp Logging Interceptor. Logs sind im Logcat sichtbar.

## Bekannte Limitierungen

- Offline-Modus nicht implementiert (TODO)
- Datensynchronisierung nur on-demand (nicht automatisch)
- Kalender-Integration noch nicht implementiert

## Zukünftige Features

- [ ] Offline-Daten-Cache
- [ ] Hintergrund-Synchronisierung
- [ ] Lokale Benachrichtigungen
- [ ] Statistiken & Analytics
- [ ] Dark Mode (Material 3 vorbereitet)
- [ ] Multi-Sprachen-Unterstützung (i18n)
- [ ] Widgets (Focus Timer, Quick Goals)

## Mitwirken

Für Fehler und Feature-Requests bitte ein Issue öffnen.

## Lizenz

MIT License - siehe LICENSE Datei im Root-Verzeichnis
