#!/usr/bin/env bash
#
# Proves check-instrumented-waits.sh refuses the shape it exists for.
#
# The guard is the only thing standing between a future test and another run that fails
# for a reason that reads like a broken feature, so it is tested like code: one fixture
# per rule, each in its own directory. A rule that stops firing — a regex that no longer
# matches the call as it is written, a filter that swallows the line — turns into a
# failing job here, on the commit that broke it, instead of a mystery timeout on an
# emulator eleven months later.
#
# The fixtures are three-line Kotlin files, so nothing needs compiling and the whole
# check costs a second.
#
# Usage: test-check-instrumented-waits.sh
set -euo pipefail

root=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
script="$root/.github/scripts/check-instrumented-waits.sh"

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

failures=0
pass() { printf 'ok    %s\n' "$1"; }
fail() {
  printf 'FAIL  %s\n' "$1"
  [ -n "${2:-}" ] && printf '%s\n' "$2" | sed 's/^/      /'
  failures=$((failures + 1))
}

# run <guard args…>; leaves the combined output in $output and returns the script's status.
run() {
  local status=0
  output=$(bash "$script" "$@" 2>&1) || status=$?
  return $status
}

expect_pass() { # <label> <guard args…>
  local label=$1
  shift
  if run "$@"; then
    pass "$label"
    return 0
  fi
  fail "$label — expected a pass, got a failure" "$output"
  return 1
}

expect_refusal() { # <label> <expected message> <guard args…>
  local label=$1 want=$2
  shift 2
  if run "$@"; then
    fail "$label — expected a failure, got exit 0" "$output"
    return 1
  fi
  if [[ $output != *"$want"* ]]; then
    fail "$label — failed for the wrong reason, wanted '$want'" "$output"
    return 1
  fi
  pass "$label"
}

# The shape that cost 1.5.5 a CI run: a screen driven by the stored settings, polled
# from a waitUntil instead of awaited off the main thread.
mkdir -p "$work/polled"
cat >"$work/polled/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        compose.waitUntil(5_000) {
            container.settings.settings.value.controlsEdge == ControlsEdge.LEFT
        }
    }
}
EOF

# The same store reached through the repository directly, which is the other way a test
# gets at it: the rule keys on the store, not on how the file names it.
mkdir -p "$work/polled-repository"
cat >"$work/polled-repository/StoreTest.kt" <<'EOF'
class StoreTest {
    @Test
    fun waitsForTheWrite() {
        compose.waitUntil(timeoutMillis = 5_000) { repository.settings.first().edge == LEFT }
    }

    private val repository = SettingsRepository(context)
}
EOF

# The rest of the family has to be refused too, otherwise the ban is one function wide
# and `waitUntilNodeCount` walks straight past it.
mkdir -p "$work/polled-node-count"
cat >"$work/polled-node-count/CountTest.kt" <<'EOF'
class CountTest {
    private val container = AppContainer(context)

    @Test
    fun theRowsAppear() {
        compose.waitUntilNodeCount(hasText("Playback"), 2, 5_000)
    }
}
EOF

# Waiting for a node in a file with no store in it is what most tests do, and it stays
# allowed: there is no write for the condition to starve.
mkdir -p "$work/waiting-on-a-node"
cat >"$work/waiting-on-a-node/PlayerTextTest.kt" <<'EOF'
class PlayerTextTest {
    @Test
    fun theTitleAppears() {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Test clip").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
EOF

# The sanctioned way, in the same kind of file as the first fixture: the helper is not
# a waitUntil, so the ban must not fire on it.
mkdir -p "$work/awaited"
cat >"$work/awaited/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performSemanticsAction(SemanticsActions.OnClick)
        val stored = compose.awaitStoredSettings(container.settings) {
            it.controlsEdge == ControlsEdge.LEFT
        }
        assertNotNull(stored)
    }
}
EOF

# Idle waits run no condition of the test's own, so they cannot hold the thread a write
# needs; a store-backed file that uses one is fine, and the `first()` beside it reads the
# value stored now rather than waiting for one.
mkdir -p "$work/waited-for-idle"
cat >"$work/waited-for-idle/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theScreenSettles() {
        compose.waitForIdle()
        assertEquals(ControlsEdge.LEFT, runBlocking { container.settings.settings.first() }.controlsEdge)
    }
}
EOF

# The second shape: the same wait written without a test rule. `runBlocking` parks the
# test thread — the one the composition's scope runs on — so a block that waits for the
# stored value freezes the write it is waiting for, exactly as `waitUntil` did.
mkdir -p "$work/blocking"
cat >"$work/blocking/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            container.settings.settings.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# `runBlockingTest` is the same block with a test dispatcher, and it has to be refused too:
# a ban that names one spelling is one rename away from being silent.
mkdir -p "$work/blocking-test"
cat >"$work/blocking-test/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() = runBlockingTest {
        compose.onNodeWithText("Left").performClick()
        val stored = container.settings.settings.first { it.controlsEdge == ControlsEdge.LEFT }
        assertNotNull(stored)
    }
}
EOF

# A hand-written poll is the same wait in a loop, and `delay` is what tells it apart from
# a block that only reads the value stored now.
mkdir -p "$work/blocking-poll"
cat >"$work/blocking-poll/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() = runBlocking {
        compose.onNodeWithText("Left").performClick()
        repeat(50) {
            val stored = container.settings.settings.first()
            if (stored.controlsEdge == ControlsEdge.LEFT) return@runBlocking
            compose.waitForIdle()
            delay(100)
        }
    }
}
EOF

# Reading on another thread is what `awaitStoredSettings` itself does, so it must stay
# allowed even though it waits: it cannot starve the thread the composition runs on.
mkdir -p "$work/blocking-off-thread"
cat >"$work/blocking-off-thread/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking(Dispatchers.IO) {
            container.settings.settings.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# Setup and assertions are not waits: a block that writes, or one that reads the value
# stored now with `first()`, leaves the composition nothing to be starved of.
mkdir -p "$work/blocking-setup"
cat >"$work/blocking-setup/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() {
        runBlocking { container.settings.setControlsEdge(ControlsEdge.BOTTOM) }
        compose.onNodeWithText("Left").performClick()
        compose.waitForIdle()
        val stored = runBlocking { container.settings.settings.first() }
        assertEquals(ControlsEdge.LEFT, stored.controlsEdge)
    }
}
EOF

# The store reached through a property the test holds, which is how a settings screen test
# usually gets at it: the block names `settings`, and a rule that only looks for
# `AppContainer` and friends reads that file as one with no store in it.
mkdir -p "$work/blocking-aliased"
cat >"$work/blocking-aliased/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings = AppContainer(context).settings

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            settings.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# The same binding split after its `=`, which is what ktfmt leaves when the initializer is
# long: the declaration has to be read across the line break, not one line at a time.
mkdir -p "$work/blocking-aliased-split"
cat >"$work/blocking-aliased-split/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings =
        AppContainer(context).settings

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            settings.filter { it.controlsEdge == ControlsEdge.LEFT }.first()
        }
        assertNotNull(stored)
    }
}
EOF

# Setup and assertions through the same property stay allowed, so following the name does
# not turn an ordinary test into a failure.
mkdir -p "$work/blocking-aliased-setup"
cat >"$work/blocking-aliased-setup/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings = AppContainer(context).settings

    @Test
    fun theChipStoresTheEdge() {
        runBlocking { settings.setControlsEdge(ControlsEdge.BOTTOM) }
        compose.onNodeWithText("Left").performClick()
        compose.waitForIdle()
        val stored = runBlocking { settings.first() }
        assertEquals(ControlsEdge.LEFT, stored.controlsEdge)
    }
}
EOF

# A property bound to the container is not a property bound to the store: waiting on what
# else it exposes is an ordinary wait, and a rule that followed the container name as a
# whole would refuse it.
mkdir -p "$work/container-alias"
cat >"$work/container-alias/PlaybackTest.kt" <<'EOF'
class PlaybackTest {
    private val app = AppContainer(context)

    @Test
    fun thePlayerStarts() {
        val playing = runBlocking {
            app.playback.state.first { it.isPlaying }
        }
        assertTrue(playing.isPlaying)
    }
}
EOF

# `by lazy { … }` builds the same store on first use, and it has no `=` for the reader to
# follow: a declaration that only understands an `=` initializer reads this name as an
# ordinary one. The type annotation is spelled out here because ktfmt leaves properties
# of this shape that way.
mkdir -p "$work/blocking-lazy"
cat >"$work/blocking-lazy/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings: SettingsRepository by lazy { AppContainer(context).settings }

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            settings.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# And the block ktfmt puts on its own lines: the initializer is inside braces that span
# several lines, so the declaration has to be read to the closing brace, not to the `{`.
mkdir -p "$work/blocking-lazy-split"
cat >"$work/blocking-lazy-split/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings by lazy {
        AppContainer(context).settings
    }

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            settings.filter { it.controlsEdge == ControlsEdge.LEFT }.first()
        }
        assertNotNull(stored)
    }
}
EOF

# Setup and assertions through the lazy property stay allowed, so following the name does
# not turn an ordinary test into a failure.
mkdir -p "$work/lazy-setup"
cat >"$work/lazy-setup/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings by lazy { AppContainer(context).settings }

    @Test
    fun theChipStoresTheEdge() {
        runBlocking { settings.setControlsEdge(ControlsEdge.BOTTOM) }
        compose.onNodeWithText("Left").performClick()
        compose.waitForIdle()
        val stored = runBlocking { settings.first() }
        assertEquals(ControlsEdge.LEFT, stored.controlsEdge)
    }
}
EOF

# A base class is where a test usually gets its store, and the test file itself never names
# the store at all: the rule has to resolve the supertype to see the wait for what it is.
mkdir -p "$work/blocking-inherited"
cat >"$work/blocking-inherited/BaseSettingsTest.kt" <<'EOF'
abstract class BaseSettingsTest {
    protected val settings: SettingsRepository by lazy { AppContainer(context).settings }
}
EOF
cat >"$work/blocking-inherited/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest : BaseSettingsTest() {
    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            settings.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# An inherited property used for setup and assertion is still an ordinary test.
mkdir -p "$work/inherited-setup"
cat >"$work/inherited-setup/BaseSettingsTest.kt" <<'EOF'
abstract class BaseSettingsTest {
    protected val settings by lazy { AppContainer(context).settings }
}
EOF
cat >"$work/inherited-setup/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest : BaseSettingsTest() {
    @Test
    fun theChipStoresTheEdge() {
        runBlocking { settings.setControlsEdge(ControlsEdge.BOTTOM) }
        compose.onNodeWithText("Left").performClick()
        compose.waitForIdle()
        val stored = runBlocking { settings.first() }
        assertEquals(ControlsEdge.LEFT, stored.controlsEdge)
    }
}
EOF

# A lazy container is not a lazy store: waiting on anything it exposes except `.settings`
# is an ordinary wait, and reading the whole name as the store would refuse it.
mkdir -p "$work/lazy-container"
cat >"$work/lazy-container/PlaybackTest.kt" <<'EOF'
class PlaybackTest {
    private val app by lazy { AppContainer(context) }

    @Test
    fun thePlayerStarts() {
        val playing = runBlocking {
            app.playback.state.first { it.isPlaying }
        }
        assertTrue(playing.isPlaying)
    }
}
EOF

# The binding sits two classes up — base → intermediate → test — so pushing it down has to
# keep going past the first hop: a loop that stops after one step leaves the test naming a
# store it has no name for, and the wait walks past.
mkdir -p "$work/blocking-inherited-twice"
cat >"$work/blocking-inherited-twice/BaseSettingsTest.kt" <<'EOF'
abstract class BaseSettingsTest {
    protected val settings: SettingsRepository by lazy { AppContainer(context).settings }
}
EOF
cat >"$work/blocking-inherited-twice/IntermediateSettingsTest.kt" <<'EOF'
abstract class IntermediateSettingsTest : BaseSettingsTest()
EOF
cat >"$work/blocking-inherited-twice/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest : IntermediateSettingsTest() {
    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            settings.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# A local alias binds the same store inside the test body — `val s = settings` — so the
# block that waits names only `s`. Without following the alias the block looks like one in
# a file that never names the store, which is the case this guard keeps missing.
mkdir -p "$work/blocking-local-alias"
cat >"$work/blocking-local-alias/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings = AppContainer(context).settings

    @Test
    fun theChipStoresTheEdge() {
        val s = settings
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            s.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# The same local alias used for setup and assertion leaves the composition nothing to wait
# for, so following the name must not turn an ordinary test into a failure.
mkdir -p "$work/local-alias-setup"
cat >"$work/local-alias-setup/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings = AppContainer(context).settings

    @Test
    fun theChipStoresTheEdge() {
        val s = settings
        runBlocking { s.setControlsEdge(ControlsEdge.BOTTOM) }
        compose.onNodeWithText("Left").performClick()
        compose.waitForIdle()
        val stored = runBlocking { s.first() }
        assertEquals(ControlsEdge.LEFT, stored.controlsEdge)
    }
}
EOF

# A local alias of the container holds the store only through `.settings`, so that is the
# shape a wait has to use for the alias to make it a wait on the store.
mkdir -p "$work/blocking-local-container-alias"
cat >"$work/blocking-local-container-alias/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() {
        val app = container
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            app.settings.settings.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# And the rest of what the container exposes stays an ordinary wait through that alias.
mkdir -p "$work/local-container-alias"
cat >"$work/local-container-alias/PlaybackTest.kt" <<'EOF'
class PlaybackTest {
    private val container = AppContainer(context)

    @Test
    fun thePlayerStarts() {
        val app = container
        val playing = runBlocking {
            app.playback.state.first { it.isPlaying }
        }
        assertTrue(playing.isPlaying)
    }
}
EOF

# `this.settings` names the property the class declares itself, so a copy of it is the same
# store under a new name; resolved by its literal text the base name is `this`, which no
# file binds, and the wait behind the alias goes unread.
mkdir -p "$work/blocking-this-alias"
cat >"$work/blocking-this-alias/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings = AppContainer(context).settings

    @Test
    fun theChipStoresTheEdge() {
        val s = this.settings
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            s.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# `super.settings` is the inherited property under the same name, so the copy names anything
# only once the qualifier is dropped and the base class's binding has been pushed down.
mkdir -p "$work/blocking-super-alias"
cat >"$work/blocking-super-alias/BaseSettingsTest.kt" <<'EOF'
abstract class BaseSettingsTest {
    protected val settings: SettingsRepository by lazy { AppContainer(context).settings }
}
EOF
cat >"$work/blocking-super-alias/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest : BaseSettingsTest() {
    @Test
    fun theChipStoresTheEdge() {
        val s = super.settings
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            s.first { it.controlsEdge == ControlsEdge.LEFT }
        }
        assertNotNull(stored)
    }
}
EOF

# The same qualified copies used for setup and assertion leave the composition nothing to
# wait for, so dropping the qualifier must not turn an ordinary test into a failure.
mkdir -p "$work/this-alias-setup"
cat >"$work/this-alias-setup/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val settings = AppContainer(context).settings

    @Test
    fun theChipStoresTheEdge() {
        val s = this.settings
        runBlocking { s.setControlsEdge(ControlsEdge.BOTTOM) }
        compose.onNodeWithText("Left").performClick()
        compose.waitForIdle()
        val stored = runBlocking { s.first() }
        assertEquals(ControlsEdge.LEFT, stored.controlsEdge)
    }
}
EOF

mkdir -p "$work/super-alias-setup"
cat >"$work/super-alias-setup/BaseSettingsTest.kt" <<'EOF'
abstract class BaseSettingsTest {
    protected val settings: SettingsRepository by lazy { AppContainer(context).settings }
}
EOF
cat >"$work/super-alias-setup/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest : BaseSettingsTest() {
    @Test
    fun theChipStoresTheEdge() {
        val s = super.settings
        runBlocking { s.setControlsEdge(ControlsEdge.BOTTOM) }
        compose.onNodeWithText("Left").performClick()
        compose.waitForIdle()
        val stored = runBlocking { s.first() }
        assertEquals(ControlsEdge.LEFT, stored.controlsEdge)
    }
}
EOF

# The store reached through a receiver rather than written bare: `context.settingsDataStore`
# is the preferences DataStore itself, so `d.data.first { … }` waits for the same write the
# tap handed the composition. A rule that only follows an initializer *starting* with the
# store reads this file as one that never names it.
mkdir -p "$work/blocking-store-receiver"
cat >"$work/blocking-store-receiver/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val d = context.settingsDataStore

    @Test
    fun theChipStoresTheEdge() {
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            d.data.first { it[controlsEdgeKey] == ControlsEdge.LEFT.name }
        }
        assertNotNull(stored)
    }
}
EOF

# Setup and assertion through that name stay allowed, so following it does not turn an
# ordinary test into a failure.
mkdir -p "$work/store-receiver-setup"
cat >"$work/store-receiver-setup/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val d = context.settingsDataStore

    @Test
    fun theChipStoresTheEdge() {
        runBlocking { d.edit { it[controlsEdgeKey] = ControlsEdge.BOTTOM.name } }
        compose.onNodeWithText("Left").performClick()
        compose.waitForIdle()
        val stored = runBlocking { d.data.first() }
        assertEquals(ControlsEdge.LEFT.name, stored[controlsEdgeKey])
    }
}
EOF

# A copy of that name is the store again, so the alias chain is walked to its end rather
# than one hop from the literal store.
mkdir -p "$work/blocking-store-chain"
cat >"$work/blocking-store-chain/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val store = context.settingsDataStore

    @Test
    fun theChipStoresTheEdge() {
        val data = store
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            data.data.first { it[controlsEdgeKey] == ControlsEdge.LEFT.name }
        }
        assertNotNull(stored)
    }
}
EOF

# And the store's own flow, copied out: `val prefs = d.data` waits where `d.data` does.
mkdir -p "$work/blocking-store-flow"
cat >"$work/blocking-store-flow/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val d = context.settingsDataStore

    @Test
    fun theChipStoresTheEdge() {
        val prefs = d.data
        compose.onNodeWithText("Left").performClick()
        val stored = runBlocking {
            prefs.first { it[controlsEdgeKey] == ControlsEdge.LEFT.name }
        }
        assertNotNull(stored)
    }
}
EOF

# A DataStore that is not the stored settings is not this rule's business: following the
# receiver's store name as such would refuse a wait the guard has no complaint about.
mkdir -p "$work/store-other"
cat >"$work/store-other/CacheTest.kt" <<'EOF'
class CacheTest {
    private val d = context.cacheDataStore

    @Test
    fun theCacheLands() {
        runBlocking { d.edit { it[cacheKey] = 1 } }
        val stored = runBlocking {
            d.data.first { it[cacheKey] != null }
        }
        assertNotNull(stored)
    }
}
EOF

# Production reaches the DataStore the same way, and there the same block is an ANR.
mkdir -p "$work/production-store-receiver"
cat >"$work/production-store-receiver/SettingsViewModel.kt" <<'EOF'
class SettingsViewModel(private val context: Context) {
    private val d = context.settingsDataStore

    fun edgeNow(): Preferences? = runBlocking {
        d.data.first { it[controlsEdgeKey] == ControlsEdge.LEFT.name }
    }
}
EOF

# Reading the value stored now through the same name is ordinary setup, in the app too.
mkdir -p "$work/production-store-read"
cat >"$work/production-store-read/SettingsReader.kt" <<'EOF'
class SettingsReader(private val context: Context) {
    private val d = context.settingsDataStore

    fun edgeNow(): Preferences? = runBlocking { d.data.first() }
}
EOF

# A commented-out wait is not a call. The filter that drops comments is easy to lose in
# a rewrite of the guard, and losing it turns every explanation of this rule into a
# failure.
mkdir -p "$work/commented"
cat >"$work/commented/SettingsEdgeTest.kt" <<'EOF'
class SettingsEdgeTest {
    private val container = AppContainer(context)

    @Test
    fun theChipStoresTheEdge() {
        // Not this: compose.waitUntil(5_000) { container.settings.first().edge == LEFT }
        val stored = compose.awaitStoredSettings(container.settings) {
            it.controlsEdge == ControlsEdge.LEFT
        }
        assertNotNull(stored)
    }
}
EOF

# Production code gets the same `runBlocking`, and there the cost is an ANR: the block parks
# whatever thread called it — usually the main thread a click just used — until DataStore
# answers. The repository is injected rather than built here, so the name is read from its
# type: a rule that only followed `= SettingsRepository(context)` would miss every
# ViewModel in this app.
mkdir -p "$work/production-blocking"
cat >"$work/production-blocking/SettingsViewModel.kt" <<'EOF'
class SettingsViewModel(private val settings: SettingsRepository) {
    fun edgeNow(): AppSettings? = runBlocking {
        settings.first { it.controlsEdge != null }
    }
}
EOF

# Handing the block to another dispatcher does not remove the ANR: the caller still parks,
# so production refuses this shape too — the exception a test file gets does not travel.
mkdir -p "$work/production-dispatched"
cat >"$work/production-dispatched/SettingsViewModel.kt" <<'EOF'
class SettingsViewModel(private val settings: SettingsRepository) {
    fun edgeNow(): AppSettings? = runBlocking(Dispatchers.IO) {
        settings.first { it.controlsEdge != null }
    }
}
EOF

# Writing, and reading the value stored now, leave nothing to wait for, so they stay allowed
# in production as they do in a test.
mkdir -p "$work/production-setup"
cat >"$work/production-setup/SettingsWriter.kt" <<'EOF'
class SettingsWriter(private val settings: SettingsRepository) {
    fun store(edge: ControlsEdge) = runBlocking { settings.setControlsEdge(edge) }

    fun current(): AppSettings? = runBlocking { settings.first() }
}
EOF

# A `runBlocking` that waits for something else — the log flush waits on a Deferred — is not
# this rule's business, and refusing it would make the guard something to work around.
mkdir -p "$work/production-other-wait"
cat >"$work/production-other-wait/LogFileWriter.kt" <<'EOF'
class LogFileWriter {
    fun flushBlocking(timeoutMillis: Long = 2_000) {
        val done = CompletableDeferred<Unit>()
        runBlocking { withTimeoutOrNull(timeoutMillis) { done.await() } }
    }
}
EOF

# Nothing to read is a pass that says so, not a crash.
mkdir -p "$work/empty"

want='waits with compose.waitUntil on a test that reads the stored settings'
want_run='waits inside runBlocking for a value the stored settings write'
want_production='waits inside runBlocking on the stored settings, which blocks the caller'

expect_refusal 'a store-backed waitUntil is refused' "$want" "$work/polled"
expect_refusal 'the store is recognised through the repository' "$want" \
  "$work/polled-repository"
expect_refusal 'the rest of the wait family is refused too' "$want" "$work/polled-node-count"
expect_pass 'waiting for a node without the store passes' "$work/waiting-on-a-node"
expect_pass 'the pumping helper in a store-backed file passes' "$work/awaited"
expect_pass 'waitForIdle in a store-backed file passes' "$work/waited-for-idle"
expect_refusal 'a runBlocking wait for the store is refused' "$want_run" "$work/blocking"
expect_refusal 'runBlockingTest is refused too' "$want_run" "$work/blocking-test"
expect_refusal 'a delay poll inside runBlocking is refused' "$want_run" "$work/blocking-poll"
expect_pass 'a runBlocking handed to another thread passes' "$work/blocking-off-thread"
expect_pass 'runBlocking in setup and assertion passes' "$work/blocking-setup"
expect_refusal 'a wait through a store-bound property is refused' "$want_run" \
  "$work/blocking-aliased"
expect_refusal 'a binding split after its = is followed' "$want_run" \
  "$work/blocking-aliased-split"
expect_pass 'setup through a store-bound property passes' "$work/blocking-aliased-setup"
expect_pass 'a container property is not the store' "$work/container-alias"
expect_refusal 'a wait through a lazy store property is refused' "$want_run" \
  "$work/blocking-lazy"
expect_refusal 'a lazy binding split over its block is followed' "$want_run" \
  "$work/blocking-lazy-split"
expect_pass 'setup through a lazy store property passes' "$work/lazy-setup"
expect_refusal 'a wait through a property inherited from a base class is refused' "$want_run" \
  "$work/blocking-inherited"
expect_pass 'setup through an inherited store property passes' "$work/inherited-setup"
expect_pass 'a lazy container property is not the store' "$work/lazy-container"
expect_refusal 'a wait through a property two classes up is refused' "$want_run" \
  "$work/blocking-inherited-twice"
expect_refusal 'a wait through a local store alias is refused' "$want_run" \
  "$work/blocking-local-alias"
expect_pass 'setup through a local store alias passes' "$work/local-alias-setup"
expect_refusal 'a wait through a local container alias is refused' "$want_run" \
  "$work/blocking-local-container-alias"
expect_pass 'a local container alias is not the store by itself' "$work/local-container-alias"
expect_refusal 'a wait through a this-qualified alias is refused' "$want_run" \
  "$work/blocking-this-alias"
expect_refusal 'a wait through a super-qualified alias is refused' "$want_run" \
  "$work/blocking-super-alias"
expect_pass 'setup through a this-qualified alias passes' "$work/this-alias-setup"
expect_pass 'setup through a super-qualified alias passes' "$work/super-alias-setup"
expect_refusal 'a wait through a store bound from a receiver is refused' "$want_run" \
  "$work/blocking-store-receiver"
expect_pass 'setup through a store bound from a receiver passes' "$work/store-receiver-setup"
expect_refusal 'a copy of a receiver-bound store is followed' "$want_run" \
  "$work/blocking-store-chain"
expect_refusal 'a copy of the store flow is followed' "$want_run" "$work/blocking-store-flow"
expect_pass 'a DataStore that is not the settings passes' "$work/store-other"
expect_refusal 'a receiver-bound store wait in the app is refused' "$want_production" \
  --production "$work/production-store-receiver"
expect_pass 'reading through a receiver-bound store in the app passes' --production \
  "$work/production-store-read"
expect_refusal 'a runBlocking wait in production code is refused' "$want_production" \
  --production "$work/production-blocking"
expect_refusal 'a dispatched runBlocking wait is refused in production too' "$want_production" \
  --production "$work/production-dispatched"
expect_pass 'a production write and a first() read pass' --production "$work/production-setup"
expect_pass 'a production runBlocking on something else passes' --production \
  "$work/production-other-wait"
expect_pass 'a commented-out wait passes' "$work/commented"

if expect_pass 'a directory with no tests passes' "$work/empty"; then
  if [[ $output != *'0 file(s) read'* ]]; then
    fail 'a directory with no tests reports how many it read' "$output"
  fi
fi

# The repository's own sources are the case this exists for, so they are run too: a fixture
# suite that passes while the real tree fails would be worse than none.
if run "$root/app/src/androidTest"; then
  pass "the repository's instrumented tests pass"
else
  fail "the repository's instrumented tests pass" "$output"
fi

if run --production "$root/app/src/main"; then
  pass "the repository's production sources pass"
else
  fail "the repository's production sources pass" "$output"
fi

if ((failures)); then
  printf '\n%d check(s) failed\n' "$failures" >&2
  exit 1
fi
echo 'all instrumented-wait checks passed'
