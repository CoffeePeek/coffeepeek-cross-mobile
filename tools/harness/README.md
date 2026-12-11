# CoffeePeek harness

Three repository workflows share one Python CLI: working-copy identity, verification
selected from a diff, and exact-SHA publication. Python 3.10+, Git and a POSIX host
(Linux/macOS) are required. No Python packages, model API keys or production account
data are needed for local planning/tests. Existing Gradle, Xcode and release workflows
remain the source of the actual checks and distribution behavior.

## 1. Select and check the working copy

From the checkout actually selected by the user/IDE, bind it once:

```bash
python3 tools/harness/coffeepeek.py doctor --bind --expected-root "$PWD"
python3 tools/harness/coffeepeek.py doctor
```

The path is stored locally as `coffeepeek.harness.workspace` in the shared Git
configuration, so another linked worktree fails the default check. It is not a
tracked personal path. `--root PATH` before the subcommand explicitly selects a
checkout; it still has to match the binding. No switch, stash, reset or install occurs.

If Studio MCP exposes the live project path, the agent passes that observed value:

```bash
python3 tools/harness/coffeepeek.py doctor --ide-project /observed/project/path
```

The CLI compares the supplied path; it cannot query Android Studio itself. Without
that observation, IDE identity is `unverified`, not assumed from the Git binding.
CI supplies its known `$GITHUB_WORKSPACE` via `--expected-root` without writing a binding.
The JSON also records HEAD, branch, dirty tracked files and untracked paths.
`doctor --expected-branch BRANCH` additionally checks the intended task branch.
Verification/release plans reject later switches even when both branches share a SHA.

## 2. Choose and run verification

```bash
# Local edits (staged + unstaged + untracked, including both rename paths):
python3 tools/harness/coffeepeek.py plan --base HEAD
# For an entire checkpoint instead, explicitly select its parent/base SHA.
python3 tools/harness/coffeepeek.py verify --plan .coffeepeek-harness/plan.json
```

| Changes | Selected checks |
| --- | --- |
| Markdown | Local links in changed documents and whitespace; no app build |
| `tools/harness`, `tools/ci`, `tools/ios`, `tools/release` | The existing unittest suite for that tool owner |
| Android-only Kotlin/resources | Affected module unit tests/lint, app DI unit tests, Direct Debug assembly + packaged DEX and function limits |
| Common Kotlin/resources/API/DTO | Android checks above, affected Kotlin/Native tests + app Native tests and Xcode Simulator compile/link |
| Native Swift/iOS configuration | iOS tooling tests and real Xcode Simulator compile/link |
| Gradle/build configuration | Broad Android unit/lint/assembly and iOS compilation/Native tests |
| Workflow definitions | Harness, CI/release tool contracts; iOS workflows additionally require Xcode |

Gradle commands use `--max-workers=6` and run sequentially. An advisory shared lock
also serializes Gradle checks started through this harness across linked worktrees;
it cannot coordinate an independent IDE/terminal build. Do not start a parallel one.
The harness does not install/launch apps or run instrumentation/automated UI tests.

The plan stores exact base/HEAD, changed paths and their content fingerprint. Before
each check and after the last, the runner recomputes commands/source identity. A
changed file, commit or edited command list invalidates the plan. Generate it again
after committing. Commands are argument arrays, never interpolated shell text.

Each run gets a new `.coffeepeek-harness/runs/ID/result.json` and local logs. A failed
first attempt is retained after retries. Gradle XML counts distinguish executed,
UP-TO-DATE and FROM-CACHE tasks. Exit codes: `0` passed, `1` failed/stale,
`2` pending required checks. A timeout is a failure, never a pass.

On Linux, required macOS checks are recorded as pending. On macOS, install/configure
the existing project toolchain and local Firebase resource as described by its iOS
build setup before running Xcode; this tool does not overwrite that configuration.
The Xcode command is unsigned Debug Simulator build only. Syntax parsing is not a
substitute for SDK compilation. Native execution and UI/device acceptance are separate.

## 3. Plan, publish and observe a release

Publication uses configured Git push credentials; observation and manual TestFlight
dispatch use an authenticated GitHub CLI (`gh`) with repository/Actions access.
An agent's connected GitHub session does not automatically authenticate these CLIs.
Failures are reported explicitly; the tool never reads/copies connector credentials.

Commit only the intended changes, integrate the requested target branches, and fetch
their latest heads before preparing the plan:

```bash
git fetch --no-tags origin develop main
python3 tools/harness/coffeepeek.py release-plan --targets develop main
python3 tools/harness/coffeepeek.py publish --plan .coffeepeek-harness/release.json
# Only when publication has been requested by the user:
python3 tools/harness/coffeepeek.py publish --plan .coffeepeek-harness/release.json --execute
python3 tools/harness/coffeepeek.py status --plan .coffeepeek-harness/release.json
```

A shallow clone must first fetch its full history (`git fetch --unshallow`); release
planning rejects truncated history instead of calculating an incorrect build number.

For a requested develop build in TestFlight:

```bash
python3 tools/harness/coffeepeek.py release-plan --targets develop --testflight develop
python3 tools/harness/coffeepeek.py publish --plan .coffeepeek-harness/release.json --execute
```

The default publish invocation only previews. `--execute` performs the already
authorized action without an interactive confirmation. The plan pins the clean
tracked HEAD/tree, shared marketing version, commit-count build number, remote
fingerprint and expected heads. Untracked Markdown notes outside app sources are
reported but never committed; other untracked files block publication because they
could affect a local build without entering the published commit.
Only existing develop/main targets are accepted. It uses fast-forward Git pushes,
with no merge/force/version bump/commit, validates remote identity and rereads heads
before each push, then confirms the published SHA. A local/remote change invalidates
the plan. A partial failure records which branch already moved; inspect it and prepare
a fresh plan before continuing. Publication itself does not infer local test success.
Each attempted branch is recorded before pushing. If a timeout/transport error makes
the server outcome uncertain, the receipt rereads heads or explicitly marks them
unverified; it does not assert that nothing was published.
To attach local evidence, add `--verification PATH_TO_RESULT_JSON` to `release-plan`.
It must match the current source/HEAD, cover changes since every target head, and have
no failed local checks. Pending macOS checks remain pending. Without a receipt the
plan explicitly says `verification.status=unverified`; it does not invent a green check.

A main push starts existing workflows automatically. TestFlight is expected only
for paths covered by its push trigger, or an explicit `--testflight` request.
The develop TestFlight request dispatches the existing workflow after checking the
branch SHA. The result remains `dispatch-requested` until a matching run is observed;
a queued/compiled/uploaded build is not reported as available to testers. A main
push already covered by its trigger does not receive a duplicate dispatch.

`status` filters workflow evidence by SHA and branch and chooses the latest matching
run. Missing runs remain `not-observed`; moved branches have `heads_match=false`.
Its summary is `pending`, `failed`, `superseded` or `ci-passed` (exit codes 2, 1, 2,
0 respectively). Successful CI does not imply tester availability.
TestFlight separately reports successful archive, upload and Apple processing steps;
tester availability remains unverified. It does not activate server update policy,
change TestFlight groups or bypass existing distribution safeguards.

```bash
# Preview a retry; execute only if the failed run uses this release's SHA:
python3 tools/harness/coffeepeek.py retry --plan .coffeepeek-harness/release.json --run-id RUN_ID
python3 tools/harness/coffeepeek.py retry --plan .coffeepeek-harness/release.json --run-id RUN_ID --execute
```

An old-SHA retry is rejected: publish the fix and use its new run instead. There is
no automatic retry loop or CI wait. Existing workflows own compilation, signing,
upload and Apple processing. GitHub API contracts: [workflow runs](https://docs.github.com/en/rest/actions/workflow-runs)
and [workflow dispatch](https://docs.github.com/en/rest/actions/workflows).

## Verification of the harness itself

```bash
python3 -m unittest discover -s tools/harness -p 'test_*.py' -v
```

Tests use temporary Git checkouts/worktrees and a local bare remote plus fake GitHub
responses. They cover wrong workspace/IDE, staged/unstaged/untracked/renamed changes,
Swift vs Android/docs routing, stale plans, command tampering, failed processes,
timeouts, cached counts, first-failure retention, dry-run vs explicit publication,
remote advancement/partial failure, old-SHA retry and upload/processing distinction.
No live GitHub write, TestFlight upload, app launch or real account operation is
performed by the tests. CI runs these contracts in `.github/workflows/harness.yml`.

### Implementation verification — 2026-12-03

Working changes on `codex/migration-harness-workflows`, based on
`bc77ac5768c53fda25f5c40a7d0edf117686f88e`. The harness selected and executed its own
61 contracts, 4 existing CI-tool tests and 59 release-tool tests: 124 passed,
0 failures/errors. Document paths and diff whitespace passed. YAML syntax parsed.
All new Python function bodies were checked against the 20-line review limit.

The main checkout was bound and checked. Invoking doctor from the earlier linked
worktree correctly failed with `Wrong working copy`; no files there were changed.
Live IDE identity remained unverified because Studio MCP was unavailable in this
session. Fake Git/GitHub scenarios certify the tooling contracts, not actual delivery.

JDK 17, `:verifyFunctionBodyLimits :composeApp:assembleDirectDebug --offline
--max-workers=6`: passed in 25 seconds, 121 recorded limits / 0 new violations;
packaged DEX runtime classes verified. No APK installation, device/UI testing,
Xcode/Apple SDK compilation, live GitHub publication or TestFlight dispatch occurred.
Full logs/JSON source fingerprints and individual check results remain locally under
the ignored `.coffeepeek-harness/` directory; app-build diagnostics are in `/tmp`.
