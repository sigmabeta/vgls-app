# `:vgls:common:telemetry:fake`

> Runs an app graph's **Telemetry** launch the way a user would, against SAGE's `TestCollector`.

For test source sets only. The desktop's and Android's launch tests use it over their real graphs.

- `bodiesOfOneLaunch`: one launch, and what it sent after a short silence. For launches that must send nothing.
- `bodiesOfTwoLaunches`: records Events in one launch, ends it once they are sent or queued, and returns what has arrived
  once the next launch has sent the rest.
- `CrashLaunches`: an app's launches around a crash, over the same files.
  - `crash` has an exception go uncaught, over the crash handler that was there before.
  - `deliver` has it queued by a launch that can't reach the collector, then sent by one that can.
  - `launchInSilence` gives a launch time to send a crash it must not send.
  - `sentOrQueued` counts the crashes sent or about to be.
- `NO_ENDPOINT`: the endpoint of a build that sends nothing.

The waits are for what the app has stored or sent, never for a fixed time; only a silence is timed. A crash before the
app has stored its crash marker is one from before it had Telemetry, which is never sent, so `crash` waits for that.
