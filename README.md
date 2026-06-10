# ⚙️ Android Resource Optimizer

> A production-grade, open-source Gradle plugin + IntelliJ/Android Studio plugin that helps Android developers **find unused resources, detect duplicates, map usage, and estimate APK size savings** — all without touching a single file automatically.

---

## ✨ Features

| Feature | Status |
|---|---|
| 🔍 Detect unused strings | ✅ |
| 🖼 Detect unused drawables | ✅ |
| 📐 Detect unused layouts | ✅ |
| 🔁 Duplicate image detection (by hash) | ✅ |
| 🔁 Duplicate string value detection | ✅ |
| 📊 Resource usage map with file:line | ✅ |
| 💾 Estimated APK size savings | ✅ |
| 🛡 Safe AutoClean (Preview) | ✅ |
| 🎭 Compose `painterResource` / `stringResource` support | ✅ |
| 🏢 Multimodule support | 🔜 Planned |

---

## 🏗 Project Structure

```
ResoucerOptimizer/
├── core/                   # Shared analysis library (used by both plugins)
├── gradle-plugin/          # io.github.sibghat65.resource-optimizer Gradle plugin
├── intellij-plugin/        # Android Studio / IntelliJ IDEA plugin
└── gradle/
    └── libs.versions.toml  # Version catalog
```

---

## ⚡ Quick Start — Gradle Plugin

### 1. Apply the plugin

In your Android app's `build.gradle.kts`:

```kotlin
plugins {
    id("com.android.application")
    id("io.github.sibghat65.resource-optimizer") version "1.0.0"
}

// Optional configuration (defaults shown):
resourceOptimizer {
    autoClean = false                       // never deletes automatically
    reportDir = "reports/resource-optimizer"
}
```

### 2. Run the analysis

```bash
./gradlew resourceOptimize
```

### 3. View the report

```
build/reports/resource-optimizer/report.json
```

---

## 📊 Report Format

```json
{
  "unusedStrings": [
    { "name": "old_welcome", "file": "src/main/res/values/strings.xml", "line": 12, "type": "STRING" }
  ],
  "unusedDrawables": [
    { "name": "ic_legacy_logo", "file": "src/main/res/drawable/ic_legacy_logo.xml", "type": "DRAWABLE" }
  ],
  "unusedLayouts": [],
  "duplicateResources": [
    {
      "type": "image",
      "hash": "d41d8cd98f00b204e9800998ecf8427e",
      "files": ["src/main/res/drawable/icon_a.png", "src/main/res/drawable/icon_b.png"],
      "estimatedWasteKb": 24.5
    }
  ],
  "resourceMap": {
    "R.string.app_name": ["src/main/res/layout/activity_main.xml:8"],
    "R.drawable.ic_launcher": ["src/main/AndroidManifest.xml:6"]
  },
  "estimatedSavingsKb": 1200,
  "generatedAt": "2024-06-08T07:00:00Z",
  "projectPath": "/Users/you/MyAndroidApp"
}
```

---

## 🪟 Android Studio Plugin

### Installation

1. Build the plugin:
   ```bash
   ./gradlew :intellij-plugin:buildPlugin
   ```
2. Install from disk:
   - Open Android Studio → **Settings → Plugins → ⚙ → Install Plugin from Disk…**
   - Select `intellij-plugin/build/distributions/Android Resource Optimizer-1.0.0.zip`

### Usage

The **Resource Optimizer** tool window appears in the right sidebar:

| Button | Action |
|---|---|
| **Scan Project** | Runs the full analysis in the background |
| **Generate Report** | Opens the JSON report in the editor |
| **🛡 AutoClean (Preview)** | Shows what would be deleted, without touching files |

Double-click any item in the results tree to **navigate directly to the file and line**.

---

## 🧱 Architecture

```
┌──────────────────────────────────────────────┐
│              :core module                    │
│  ProjectScanner → Analyzers → ResourceReport │
│  StringAnalyzer  DrawableAnalyzer  Layout…   │
│  DuplicateDetector  ResourceCleaner          │
└──────────┬───────────────────────┬───────────┘
           │                       │
    ┌──────▼──────┐        ┌───────▼──────────┐
    │ Gradle Task │        │ IntelliJ Plugin   │
    │ :gradle-    │        │ :intellij-plugin  │
    │  plugin     │        │ AnalysisService   │
    │  resource-  │        │ ToolWindow + Tree │
    │  Optimize   │        │ Actions           │
    └─────────────┘        └──────────────────┘
```

---

## 🧠 Detection Rules

### Strings
Searches for usage in:
- `R.string.<name>` — Kotlin / Java
- `getString(R.string.<name>)` — Activity/Fragment
- `stringResource(R.string.<name>)` — Jetpack Compose
- `@string/<name>` — XML layouts / other XMLs

### Drawables
Searches for usage in:
- `R.drawable.<name>` / `R.mipmap.<name>` — Kotlin / Java
- `painterResource(R.drawable.<name>)` — Jetpack Compose
- `@drawable/<name>` / `@mipmap/<name>` — XML

### Layouts
Searches for usage in:
- `R.layout.<name>` — Kotlin / Java (`setContentView`, `inflate`)
- `@layout/<name>` — XML (`<include>`, data binding)

### Duplicates
- **Images**: MD5 hash comparison across all drawable/mipmap files
- **Strings**: Exact value match + whitespace-normalised match

---

## 🛡 Safety

> **No file is ever deleted automatically.**

- The Gradle task runs with **AutoClean disabled by default** (`autoClean = false`).
- The IDE plugin's "Clean" button is always a **simulation** with a confirmation dialog.
- To actually apply changes, you must explicitly set `autoClean = true` **and** confirm.

---

## 🔧 Building from Source

```bash
# Clone
git clone https://github.com/Sibghat65/Android-Resources-Optimizer.git
cd resource-optimizer

# Build all modules
./gradlew build

# Run core unit tests
./gradlew :core:test

# Build the IntelliJ plugin zip
./gradlew :intellij-plugin:buildPlugin
# Output: intellij-plugin/build/distributions/*.zip
```

---

## 🗺 Roadmap

- [ ] Multimodule Android project support
- [ ] Color / dimension unused resource detection
- [ ] Per-resource-type APK size breakdown
- [ ] AI-powered suggestions for resource consolidation
- [ ] Gradle configuration cache compatibility
- [ ] JetBrains Marketplace publishing

---

## 🤝 Contributing

Contributions are welcome! Please open an issue first to discuss what you'd like to change.

1. Fork the repo
2. Create a feature branch: `git checkout -b feature/my-feature`
3. Add tests for new analyzer rules
4. Submit a pull request

---

## 📄 License

```
Copyright 2024 Resource Optimizer Contributors

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0
```
