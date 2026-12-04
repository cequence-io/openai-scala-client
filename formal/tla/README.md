# TLA+ specs

The concurrent designs of the library, model-checked with TLC - what each spec models and checks:
[docs/verification.md](../../docs/verification.md).

| Spec | Design | Configurations | Mutants |
|---|---|---|---|
| `ObserveStream.tla` | one observation per run of a stream (`ChatCompletionObserving.stream`) | `ObserveStream`, `ObserveStreamDetached` (hold); `ObserveStreamInterruptible` (the design until 2.1.0's fix, fails `ObservationDelivered`) | M1-M4 |
| `ManagedAgentTurn.tla` | a managed-agent turn on the typed stream: subscription, POST, pause, cleanup | `ManagedAgentTurn`, `ManagedAgentResume` (hold) | M1-M7 |

`./check.sh [--fetch] [--list] [name...]` translates each spec's PlusCal algorithm, runs TLC on every configuration and
mutant (`mutants/*.patch`, one seeded bug each) and compares the outcome with the expected one - the specs must hold,
the mutants and the superseded design must fail with the recorded invariant. `--fetch` downloads the pinned TLA+ tools
jar (checked against its SHA-256) into `target/`. Every label of an algorithm is one atomic step of the implementation.
The Scala members the specs model are pinned in `../pins.txt` (`sbt formalPins`).
