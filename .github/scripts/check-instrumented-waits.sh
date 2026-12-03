#!/usr/bin/env bash
#
# Fails when an instrumented test polls for a stored setting on the main thread.
#
# `ComposeTestRule.waitUntil` runs its condition on the UI thread. A DataStore write
# started by a tap resumes on that same thread, so a condition that reads the store
# back blocks the write it is waiting for: the flow never emits, the wait runs out, and
# the test reports that the tap stored nothing while the feature works. 1.5.5 lost a CI
# run to exactly that — "tapping the chip did not store the edge" was read as a broken
# settings screen and was not one.
#
# The fix is `awaitStoredSettings` in
# app/src/androidTest/java/com/nardech/vdoplayer/testing/StoredSettingsWaits.kt: it reads
# the store on Dispatchers.IO in short slices and gives the test thread back to the
# composition in between, because the composition's scope — which a tap hands its write
# to — is driven from that thread. It still returns null when nothing matched inside the
# window, so a write that really did not happen still fails the test.
#
# So the rule is narrow and total: a file that reaches the real store (AppContainer,
# SettingsRepository, settingsDataStore, container.settings) may not use the waitUntil
# family at all. Waiting for a node in a file with no store in it stays fine, which is
# nearly every instrumented test here.
#
# A second shape does the same thing without a test rule: a `runBlocking` (or
# `runBlockingTest`) whose block parks the test thread until the store holds the value it
# waits for. The composition's scope — which a tap hands its write to — is driven from
# that thread, so the write cannot resume until the block returns: the window expires and
# the store is right a moment later. Only the waits that need a value are refused
# (`first { … }`, `first(predicate)`, `filter`, `collect`, a `delay` poll). A block that
# writes, or that reads `first()` — the value stored now, with nothing to wait for — is
# ordinary setup and stays allowed, as does one dispatched to another thread, which is the
# shape `awaitStoredSettings` itself uses.
#
# A property bound from the store — `private val settings = AppContainer(context).settings`,
# or the same store built on first use with `by lazy { … }` — is the store under that
# name, and a wait through it is the same wait, so the names a file binds are followed as
# well, including the ones it inherits from a base class. The same goes for a name bound
# through a receiver, `private val d = context.settingsDataStore`, and for a copy of a copy
# of one (`val f = d.data`): an alias is resolved however many names away the store is.
#
# The app itself has no test rule to hand the wait to, so the same shape there is an ANR
# rather than a flaky test: the `runBlocking` parks whatever thread called it — a click, a
# composition, an application start — until the store answers, and the store needs that
# thread back to finish. `--production` (default app/src/main) therefore refuses the wait
# absolutely: dispatching the block elsewhere still parks the caller, so
# `runBlocking(Dispatchers.IO)` is refused there too, which is the exception a test file
# gets. Collect the flow where it is shown instead, or launch the work in a scope and
# return.
#
# Usage:
#   bash .github/scripts/check-instrumented-waits.sh [dir]               # androidTest
#   bash .github/scripts/check-instrumented-waits.sh --production [dir]  # app/src/main
#
# The self-test beside this file (test-check-instrumented-waits.sh) feeds the script one
# fixture per rule, so a rule that stops firing is a failing job rather than a quiet one.
set -euo pipefail

root=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)

mode=test
case ${1:-} in
  --production) mode=production; shift ;;
esac

if [[ $mode == production ]]; then
  target=${1:-$root/app/src/main}
else
  target=${1:-$root/app/src/androidTest}
fi

if [[ ! -d $target ]]; then
  printf 'no %s source directory at %s\n' "$mode" "$target" >&2
  exit 1
fi

# The wait family. `waitForIdle` and the main clock are deliberately absent: neither
# runs a condition of the test's own, so neither can hold the thread a write needs.
waits='\b(waitUntil|waitUntilExactlyOneExists|waitUntilAtLeastOneExists|waitUntilDoesNotExist|waitUntilNodeCount)[[:space:]]*[({]'
# The ways a file gets hold of the real, stored settings. A property or parameter whose
# type is the store is followed as well (see record_typed below): production code is handed
# the repository rather than building it, and the wait looks the same either way.
store='\b(AppContainer|SettingsRepository|settingsDataStore)\b|container\.settings'
# The suspending calls that wait for a value, as opposed to reading the one stored now:
# `first()` returns what is there, `first { … }` waits for it to match.
stored_wait='(first[[:space:]]*[({][[:space:]]*[^)[:space:]]|(filter|collect|delay)[[:space:]]*[({])'

# The names a file binds to the store itself — `private val settings =
# AppContainer(context).settings`, or the same store built on first use,
# `protected val settings: SettingsRepository by lazy { AppContainer(context).settings }` —
# one record per binding: `<file> <tab> <name> <tab> settings|container`.
#
# Only an initializer that *starts* with the store is followed: a helper call that merely
# receives the store (`awaitStoredSettings(store) { … }`) says nothing about what the name
# holds, and following it would refuse the fix this guard points at. A name bound to the
# container is followed only as `<name>.settings`, so a wait on anything else the container
# exposes stays an ordinary wait.
#
# A test that inherits the property — `class SettingsEdgeTest : BaseSettingsTest()`, with
# the binding in the base — names the store just as much, and its own file never mentions
# the store at all, so supertypes are resolved by simple name across the whole tree and each
# binding is pushed down through every class below it, however many steps that is (base →
# intermediate → test). Simple names only: two classes called the same in different packages
# are read as one, which at worst refuses a wait in a file that already reaches the store.
#
# A name bound in a block is the store under another name too: `val s = settings` inside a
# test body, or `val app = container` with the wait on `app.settings`. The alias is resolved
# against the names above — including the inherited ones — so a wait that names only `s` is
# still read as a wait on the store. A qualified copy names the same property: `val s =
# this.settings` and `val s = super.settings` are the copy a bare `settings` would be, so
# the `this.`/`super.` prefix is dropped before the copy is resolved.
store_bindings() {
  awk '
    # The supertypes of a class head, by simple name: `class A : B(), C {` binds the names
    # A inherits from B and C.
    function supers_of(cls, rest,   i, end, c, depth, list, parts, n, k, part, name) {
      end = length(rest)
      depth = 0
      for (i = 1; i <= end; i++) {
        c = substr(rest, i, 1)
        if (c == ":" && depth <= 0 && substr(rest, i + 1, 1) != ":") break
        if (c == "(" || c == "<") depth++
        else if (c == ")" || c == ">") depth--
      }
      if (i > end) return
      list = substr(rest, i + 1)
      depth = 0
      for (i = 1; i <= length(list); i++) {
        c = substr(list, i, 1)
        if (c == "{" && depth <= 0) break
        if (c == "(" || c == "<") depth++
        else if (c == ")" || c == ">") depth--
      }
      if (i <= length(list)) list = substr(list, 1, i - 1)
      n = split(list, parts, ",")
      for (k = 1; k <= n; k++) {
        part = parts[k]
        gsub(/^[ \t]+/, "", part)
        gsub(/[ \t]+$/, "", part)
        if (!match(part, /^[A-Za-z_][A-Za-z0-9_]*/)) continue
        name = substr(part, RSTART, RLENGTH)
        if (name == "by") continue
        super_of[cls, ++super_count[cls]] = name
        # The same edge the other way round, so a binding can be pushed down to the
        # classes that inherit it rather than searched for upwards from each one.
        sub_of[name, ++sub_count[name]] = cls
      }
    }

    # A class head says which store-bound names the class inherits; the body says which
    # names belong to it.
    function record_class(statement,   head, name, rest) {
      if (!match(statement, /(^|[ \t])((abstract|open|sealed|internal|private|protected|public|data|enum|annotation|expect|actual|value)[ \t]+)*(class|object)[ \t]+[A-Za-z_][A-Za-z0-9_]*/)) return 0
      head = substr(statement, RSTART, RLENGTH)
      name = head
      sub(/^.*[ \t]/, "", name)
      rest = substr(statement, RSTART + RLENGTH)
      klass = name
      declared[FILENAME, name] = 1
      supers_of(name, rest)
      # The properties in the head — `class Vm(private val settings: SettingsRepository)` —
      # belong to this class, and nothing else in the file initializes them.
      record_typed(statement, name)
      return 1
    }

    # `this.settings` and `super.settings` name the property a bare `settings` does, so the
    # qualifier is dropped before the copy is resolved: left on, the base name is `this` or
    # `super`, which no file ever binds, and the copy is dropped as naming nothing.
    function unqualify(alias) {
      while (alias ~ /^(this|super)[.]/) sub(/^(this|super)[.]/, "", alias)
      return alias
    }

    # A name the file is handed rather than initializes — a constructor property
    # (`class SettingsViewModel(private val settings: SettingsRepository)`) or a parameter
    # (`fun load(settings: SettingsRepository)`) — is the store under that name too, and
    # production code is usually built this way rather than by constructing the repository
    # itself. The type says what the name holds, which is what the waiting block needs.
    function record_typed(text, cls,   pattern, rest, seen, name, type_of) {
      pattern = "[A-Za-z_][A-Za-z0-9_]*[ \t]*:[ \t]*(SettingsRepository|AppContainer|DataStore[ \t]*<[ \t]*Preferences[ \t]*>)"
      rest = text
      while (match(rest, pattern)) {
        seen = substr(rest, RSTART, RLENGTH)
        name = seen
        sub(/[ \t]*:.*$/, "", name)
        type_of = (seen ~ /:[ \t]*AppContainer/ ? "container" : "settings")
        if (cls == "") bound[FILENAME, name] = type_of
        else class_bound[cls, name] = type_of
        rest = substr(rest, RSTART + RLENGTH)
      }
    }

    function record(statement,   name, rest, init, held, shape, tail) {
      if (record_class(statement)) return
      # A parameter list — `fun load(settings: SettingsRepository)` — binds the name for the
      # whole file, which is as precise as this reader gets.
      record_typed(statement, "")
      if (!match(statement, /(val|var)[ \t]+[A-Za-z_][A-Za-z0-9_]*/)) return
      name = substr(statement, RSTART, RLENGTH)
      sub(/^(val|var)[ \t]+/, "", name)
      rest = substr(statement, RSTART + RLENGTH)
      if (match(rest, /^[ \t]*(:[^=]*)?[ \t]*=[ \t]*/)) {
        init = substr(rest, RSTART + RLENGTH)
      } else if (match(rest, /^[ \t]*(:[^=]*)?[ \t]*by[ \t]+lazy([ \t]*\([^)]*\))?[ \t]*\{[ \t]*/)) {
        # The same store, built on first use: `by lazy { … }` has no `=` to read, and a
        # declaration that only reads an `=` initializer misses it.
        init = substr(rest, RSTART + RLENGTH)
      } else {
        return
      }
      # What the initializer leaves behind — a `;`, the closing brace of a `by lazy` block —
      # is not part of what the name holds, and a qualified copy names the property a bare
      # one would, so both are settled before the initializer is read.
      shape = init
      sub(/[ \t]+$/, "", shape)
      sub(/[};]+$/, "", shape)
      sub(/[ \t]+$/, "", shape)
      shape = unqualify(shape)

      # The store arrives through a receiver as often as it is spelled bare: `private val d =
      # context.settingsDataStore` holds the preferences DataStore under the name `d`, and
      # `runBlocking { d.data.first { … } }` waits for exactly what the store waits for. What
      # the name holds is the last segment of the initializer, which decides on its own — the
      # receiver says nothing (`val c = context` is not the store), and neither does a helper
      # that merely receives it.
      held = ""
      if (shape ~ /^AppContainer[ \t]*\(/) {
        # The container is not the store; only what it holds is.
        held = (shape ~ /[.]settings([^A-Za-z0-9_]|$)/ ? "settings" : "container")
      } else if (shape ~ /^(SettingsRepository|settingsDataStore)([^A-Za-z0-9_]|$)/) {
        held = "settings"
      } else {
        tail = shape
        sub(/^.*[.]/, "", tail)
        if (tail ~ /^(SettingsRepository|settingsDataStore)$/) held = "settings"
        else if (tail == "AppContainer") held = "container"
        else if (shape ~ /^container[.]settings([^A-Za-z0-9_]|$)/) held = "settings"
      }

      # A local alias — `val s = settings` in a test body — holds the same store under a new
      # name, and the block that waits through it names only `s`. What the copied name holds
      # is known only after the whole tree is read, since the copy may be another copy, so it
      # is kept here and resolved at the end.
      if (held == "" && shape ~ /^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)?$/)
        alias_init[FILENAME, name] = shape
      if (held == "") return
      if (klass == "") bound[FILENAME, name] = held
      else class_bound[klass, name] = held
    }

    FNR == 1 { klass = "" }

    {
      text = $0
      sub(/^[ \t]*\/\/.*$/, "", text)
      sub(/[ \t]\/\/.*$/, "", text)
      if (text ~ /^[ \t]*$/) next
      pending = (pending == "" ? text : pending " " text)
      parens = 0
      braces = 0
      for (i = 1; i <= length(pending); i++) {
        c = substr(pending, i, 1)
        if (c == "(") parens++
        else if (c == ")") parens--
        else if (c == "{") braces++
        else if (c == "}") braces--
      }
      tail = pending
      sub(/[ \t]+$/, "", tail)
      # A closing brace on its own ends the class body, so the next top-level declaration
      # is not read as one of that class.
      if (pending ~ /^[ \t]*}[ \t]*$/) klass = ""
      continuing = (parens > 0 || substr(tail, length(tail), 1) == "=")
      # `by lazy { … }` opens a block instead of an expression, so its body is joined until
      # the block closes rather than stopping at the first line.
      if (!continuing && braces > 0 && pending ~ /(val|var)[ \t]+[A-Za-z_][A-Za-z0-9_]*[ \t]*(:[^=]*)?[ \t]*by[ \t]+lazy/)
        continuing = 1
      if (continuing) next
      record(pending)
      pending = ""
    }

    END {
      if (pending != "") record(pending)
      # A name in a base class reaches every class below it, however many steps down, so
      # each binding is pushed to the classes that extend it until nothing more is added.
      do {
        changed = 0
        total = 0
        for (key in class_bound) keys[++total] = key
        for (i = 1; i <= total; i++) {
          split(keys[i], parts, SUBSEP)
          cls = parts[1]
          name = parts[2]
          for (j = 1; j <= sub_count[cls]; j++) {
            child = sub_of[cls, j] SUBSEP name
            if (!(child in class_bound)) {
              class_bound[child] = class_bound[keys[i]]
              changed = 1
            }
          }
        }
      } while (changed)

      # What each file holds the store under: the properties it declares, and the ones the
      # classes it declares inherit.
      for (key in bound) {
        split(key, parts, SUBSEP)
        file_holds[parts[1], parts[2]] = bound[key]
      }
      for (key in declared) {
        split(key, parts, SUBSEP)
        file = parts[1]
        cls = parts[2]
        for (binding in class_bound) {
          split(binding, fields, SUBSEP)
          if (fields[1] == cls) file_holds[file, fields[2]] = class_bound[binding]
        }
      }

      # A local alias is resolved against those names, and an alias of an alias is walked
      # until nothing more is added: `val s = settings`, `val t = s`, `val app = container`.
      do {
        changed = 0
        for (key in alias_init) {
          split(key, parts, SUBSEP)
          file = parts[1]
          name = parts[2]
          if ((file SUBSEP name) in file_holds) continue
          alias = alias_init[key]
          held = ""
          if ((file SUBSEP alias) in file_holds) {
            held = file_holds[file, alias]
          } else if (alias ~ /^[A-Za-z_][A-Za-z0-9_]*[.]settings$/) {
            # The container is not the store; only what it holds is.
            base = alias
            sub(/[.]settings$/, "", base)
            if ((file SUBSEP base) in file_holds && file_holds[file, base] == "container")
              held = "settings"
          } else if (alias ~ /^[A-Za-z_][A-Za-z0-9_]*[.]data$/) {
            # `val prefs = d.data` is the flow the store publishes, so it waits where the
            # store does — one more name between the receiver and the block.
            base = alias
            sub(/[.]data$/, "", base)
            if ((file SUBSEP base) in file_holds && file_holds[file, base] == "settings")
              held = "settings"
          }
          if (held != "") {
            file_holds[file, name] = held
            changed = 1
          }
        }
      } while (changed)

      for (key in file_holds) {
        split(key, parts, SUBSEP)
        printf "%s\t%s\t%s\n", parts[1], parts[2], file_holds[key]
      }
    }
  ' "$@"
}

# What each file holds the store under is read for the whole tree first: a test that
# inherits the property names only its base class, and the base class may be another file.
bindings_map=$(mktemp)
trap 'rm -f "$bindings_map"' EXIT
test_files=()
while IFS= read -r -d '' path; do
  test_files+=("$path")
done < <(find "$target" -type f -name '*.kt' -print0)
if [ "${#test_files[@]}" -gt 0 ]; then
  store_bindings "${test_files[@]}" >"$bindings_map"
fi

files=0
offenders=0
polled=0
blocked=0
blocked_production=0

while IFS= read -r -d '' path; do
  files=$((files + 1))

  # A wait may name a property the file bound from the store rather than the store itself,
  # so what the file binds is read before the blocks that might use it. A subclass file
  # never mentions the store, only the base class it inherits the name from, so it is read
  # even when it holds no store of its own.
  store_here=$store
  bindings=$(awk -F '\t' -v file="$path" '$1 == file { print $2 "\t" $3 }' "$bindings_map")

  if [[ -z $bindings ]] && ! grep -qE "$store" "$path"; then
    continue
  fi
  if [[ -n $bindings ]]; then
    settings_names=$(printf '%s\n' "$bindings" | awk -F '\t' '$2 == "settings" { print $1 }' | sort -u | tr '\n' '|')
    container_names=$(printf '%s\n' "$bindings" | awk -F '\t' '$2 == "container" { print $1 }' | sort -u | tr '\n' '|')
    if [[ -n $settings_names ]]; then
      store_here="$store_here|\\b(${settings_names%|})\\b"
    fi
    if [[ -n $container_names ]]; then
      store_here="$store_here|\\b(${container_names%|})\\.settings\\b"
    fi
  fi

  # An import names the function without calling it, and a commented-out line is not
  # code; both are skipped so the rule reports what the compiler would run. The wait family
  # is a test API, so in the app only the `runBlocking` rule applies.
  if [[ $mode != production ]]; then
    hits=$(grep -nE "$waits" "$path" | grep -vE '^[0-9]+:[[:space:]]*(//|import )' || true)
    while IFS= read -r hit; do
      [[ -n $hit ]] || continue
      printf '%s:%s: waits with compose.waitUntil on a test that reads the stored settings\n' \
        "${path#"$root"/}" "${hit%%:*}"
      polled=1
      offenders=$((offenders + 1))
    done <<<"$hits"
  fi

  # The second shape, one record per call: `<line> <tab> <off the test thread?> <tab>
  # <the block on one line>`. Braces are counted rather than pattern-matched, so a
  # multi-line block and a lambda inside it are read as one call; comments are dropped
  # first, so the explanation of this rule does not trip it.
  blocks=$(awk '
    {
      text = $0
      sub(/^[ \t]*\/\/.*$/, "", text)
      sub(/[ \t]\/\/.*$/, "", text)
      end = length(text)
      i = 1
      while (i <= end) {
        if (!open) {
          if (substr(text, i, 11) == "runBlocking") {
            j = i + 11
            if (substr(text, j, 4) == "Test") j += 4
            while (j <= end && substr(text, j, 1) ~ /[ \t]/) j++
            following = substr(text, j, 1)
            if (following == "(" || following == "{") {
              open = 1; saw = 0; parens = 0; braces = 0
              head = ""; body = ""; started = NR
              i = j
              continue
            }
          }
          i++
          continue
        }

        char = substr(text, i, 1)
        if (!saw) {
          if (char == "(") parens++
          else if (char == ")") parens--
          else if (char == "{" && parens <= 0) { saw = 1; braces = 1; i++; continue }
          head = head char
          i++
          continue
        }

        if (char == "{") braces++
        else if (char == "}") {
          braces--
          if (braces == 0) {
            print started "\t" (head ~ /Dispatchers\./ ? 1 : 0) "\t" body
            open = 0; saw = 0; head = ""; body = ""
            i++
            continue
          }
        }
        body = body char
        i++
      }
      if (open && saw) body = body " "
    }
  ' "$path")

  while IFS=$'\t' read -r started dispatched body; do
    [[ -n $started ]] || continue
    # In a test, handed to another thread — `runBlocking(Dispatchers.IO) { … }`, the shape
    # the helper itself uses — it cannot starve the thread the composition runs on. In the
    # app there is no such excuse: the caller is still parked, so it is refused however the
    # block is dispatched.
    [[ $dispatched == 1 && $mode == test ]] && continue
    # A block that does not reach the store has nothing to wait for, and a block that
    # writes or reads `first()` gives the composition its turn inside the window.
    printf '%s\n' "$body" | grep -qE "$store_here" || continue
    printf '%s\n' "$body" | grep -qE "$stored_wait" || continue
    if [[ $mode == production ]]; then
      printf '%s:%s: waits inside runBlocking on the stored settings, which blocks the caller\n' \
        "${path#"$root"/}" "$started"
      blocked_production=1
    else
      printf '%s:%s: waits inside runBlocking for a value the stored settings write\n' \
        "${path#"$root"/}" "$started"
      blocked=1
    fi
    offenders=$((offenders + 1))
  done <<<"$blocks"
done < <(find "$target" -type f -name '*.kt' -print0)

if ((offenders)); then
  if [[ $mode != production ]]; then
    cat >&2 <<'EOF'

Wait for the stored value with the helper that keeps the composition running:

    val stored = compose.awaitStoredSettings(container.settings) {
        it.controlsEdge == ControlsEdge.LEFT
    }
    assertNotNull("tapping the chip did not store the edge", stored)

`awaitStoredSettings` lives in app/src/androidTest/java/com/nardech/vdoplayer/testing/.
EOF
  fi
  if ((blocked_production)); then
    cat >&2 <<'EOF'

A `runBlocking` in the app parks whatever thread called it — a click, a composition, the
application start — until the store answers, and a main thread parked that long is an ANR.
Collect `settings` where it is shown (the screens already do), or launch the work in a
scope and return; a block handed to another dispatcher still parks the caller.
EOF
  fi
  if ((polled)); then
    cat >&2 <<'EOF'

A `waitUntil` runs its condition on the UI thread, which is where the composition runs
the write a tap handed it, so it blocks the write it waits for and makes a working
feature look broken. Waiting for a node is still fine in a file that does not read the
store.
EOF
  fi
  if ((blocked)); then
    cat >&2 <<'EOF'

A `runBlocking` that waits parks the test thread the composition is driven from, so it
holds the same write for the whole window. Read the current value with `first()` and let
the helper above do the waiting, or hand the block to another thread —
`runBlocking(Dispatchers.IO) { … }` — which is what the helper itself does.
EOF
  fi
  exit 1
fi

if [[ $mode == production ]]; then
  printf 'no production code waits on the stored settings with runBlocking (%d file(s) read)\n' \
    "$files"
else
  printf 'no instrumented test waits on the stored settings from the test thread (%d file(s) read)\n' \
    "$files"
fi
