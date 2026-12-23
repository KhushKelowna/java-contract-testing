# java-contract-testing

API and contract testing in Java, written with Claude Code: four small library services, their
REST Assured and Pact tests, and a release check that blocks a change that would break another team.

## Source of truth

- `docs/requirements.md` holds the requirements. Update it first when behaviour changes, and put the
  ID in the test's display name, e.g. `@DisplayName("REQ-REL-003: ...")`.
- `contracts/` is written by the consumer tests. Never edit it by hand: run `mvn clean package`, then
  `java -jar release-check/target/release-check.jar contracts`.
- `changes.yaml` holds the experiment. `results/experiment.json` is written by the `experiment`
  command. Never edit it by hand.

## Rules

- A consumer's contract asks only for what its code reads. Match types and formats, not example
  values, unless the code depends on the exact value.
- Never loosen a contract, an expected `kind` or a journey to make a run pass. If a result surprises
  you, find out who is right first.
- A new kind of breaking change goes in `changes.yaml`. If the check cannot see it, it goes in as a
  `blind-spot` with a `why` and an `instead`.
- The release check must never pass something it did not check (REQ-REL-005).
- Services share no code. A shared model would hide the very problem this repository is about.
- All data is made up. No real company data, names or code.

## Stack

- Java 21, Maven, Javalin, Jackson, JUnit 5, REST Assured, Pact JVM, AssertJ. No Spring, no database,
  no Docker. Pact JVM 4.7 needs JUnit 5, not 6.
- Pure logic in `release-check` gets unit tests. Pact's usage tracking stays off (`pact_do_not_track`).
- The results page is plain HTML, CSS and JavaScript in `site/`. No framework and no chart library.

## Commands

- `mvn spotless:apply` formats, `mvn verify` runs every test.
- `java -jar release-check/target/release-check.jar` lists the release check's commands.
- `experiment --only <id>` tries one change (about 20 seconds). All of them take a few minutes.
- After changing a service: `mvn clean package`, `contracts`, `experiment`, then commit the results.

## Git workflow

- Small Conventional Commits. Keep the `Co-Authored-By: Claude` trailer. Pull requests list the
  requirement IDs covered and how the change was verified. Never merge with CI red or running.

## Ask first

- New dependencies, a paid service, or loosening a check.
