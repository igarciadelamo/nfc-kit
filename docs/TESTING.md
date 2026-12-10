# Testing

How to exercise NFC Kit from instrumentation tests, and the one
`ActivityScenario` limitation that needs a workaround.

For where the test code must run (the app's `androidTest` source set, a
`com.android.test` module or adb), see
[Tap from test code](../README.md#5-tap-from-test-code) and the
[FAQ](FAQ.md#can-i-use-it-from-espresso-compose-or-uiautomator-tests).

## ActivityScenario teardown after setIntent()

If the Activity under test calls `setIntent(intent)` in `onNewIntent()` — the
normal shape for NFC dispatch — `ActivityScenario` can fail during teardown:

```
Activity never becomes requested state "[DESTROYED]" (last lifecycle transition = "PAUSED")
```

The tag is delivered, the callback runs and the assertions pass. The failure is
in `androidx.test:core`, not in `:nfc-test`, and it affects `ActivityScenario`,
`ActivityScenarioRule` and Compose's `createAndroidComposeRule`.

### Why

`ActivityScenario` only reacts to lifecycle events from the Activity whose
intent still matches the launch intent (`activityMatchesIntent()`). Calling
`setIntent()` replaces the Activity's intent with the NFC intent, so the action
and data no longer match. Every later event is ignored, including `ON_DESTROY`:

```
ActivityScenario: Activity lifecycle changed event received but ignored because the intent does not match.
```

`close()` then waits for its 45-second timeout and throws. The upstream issue is
[android/android-test#1939](https://github.com/android/android-test/issues/1939).

### Minimal repro

```kotlin
@Test
fun tapThenClose() {
    val scenario = ActivityScenario.launch(MainActivity::class.java)
    NfcKit.tap(TAG_JSON, DeliveryMode.FOREGROUND)
    // Wait for onNewIntent and assert the delivery.
    scenario.close() // AssertionError after ~45 s
}
```

### Workaround

Capture the launch intent before the tap, restore it and finish the Activity
before closing:

```kotlin
val scenario = ActivityScenario.launch(MainActivity::class.java)
var launchIntent: Intent? = null
scenario.onActivity { launchIntent = Intent(it.intent) }

NfcKit.tap(TAG_JSON, DeliveryMode.FOREGROUND)
// Wait for the delivery and assert.

scenario.onActivity { activity ->
    activity.setIntent(checkNotNull(launchIntent))
    activity.finish()
}
scenario.close()
```

Restoring the intent is the essential part: without it, `close()` keeps waiting
for an `ON_DESTROY` that `ActivityScenario` discards. `finish()` is optional —
`close()` finishes the Activity too — but doing it in the same main-thread
action avoids a race with another `onNewIntent()` between restore and close.

The sample keeps this in
[`ScenarioTracker.kt`](../sample/src/androidTest/java/es/igarciadelamo/nfctest/sample/ScenarioTracker.kt),
which captures every launch intent and applies the same sequence to both
instrumentation suites.

### With ActivityScenarioRule

The rule closes the scenario after your `@After` methods run, so restore and
finish there:

```kotlin
private lateinit var launchIntent: Intent

@get:Rule
val rule = ActivityScenarioRule(MainActivity::class.java)

@Before
fun captureLaunchIntent() {
    rule.scenario.onActivity { launchIntent = Intent(it.intent) }
}

@After
fun restoreLaunchIntent() {
    rule.scenario.onActivity { activity ->
        activity.setIntent(launchIntent)
        activity.finish()
    }
}
```

`createAndroidComposeRule<MainActivity>()` wraps an `ActivityScenarioRule`;
use its `activityRule.scenario` the same way, before the rule tears down Compose
and the Activity.

### If you would rather not use ActivityScenario

For an Activity that replaces its intent, you can launch it with
`Instrumentation.startActivitySync(...)` and finish it yourself, or exercise the
flow through adb/UiAutomator as `:sample-e2e` does. Delivery and assertions are
identical; only `ActivityScenario`'s lifecycle bookkeeping breaks.
