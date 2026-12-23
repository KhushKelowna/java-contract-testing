# java-contract-testing

API and contract testing in Java: four small services, and a **release check that stops one team's
change from breaking another team**. Built with Claude Code.

**Live results:** https://khushkelowna.github.io/java-contract-testing/

![The results page: a change that renames a field, the services it breaks, and what each kind of test said](docs/images/results-page.png)

When several teams own services that call each other, every team can have a green build and
production can still break. A team renames a field, updates its own tests, and finds out from the
other team that somebody was reading it. This repository shows a way to find out before the release,
and measures how well it works.

## What was measured

We made 30 real code changes to the services, one at a time, each with the edits its team would make
to its own tests. Then we ran the release check, and after that the real services together to see
who was hurt.

| | Harmful changes stopped (21) | False alarms (9 harmless changes) |
| --- | --- | --- |
| The changed team's own tests | 0 of 21 | 0 |
| **Contract check** | **17 of 21** | **0 of 9** |

- The team's own tests stop nothing **by design**: each change includes the test edits, as it would
  in real life.
- **The contract check missed 4**, and these are in the experiment on purpose. A contract knows the
  shape of an answer, not its meaning: a fee that changes from "total" to "per day" is still a number.
  The [results page](https://khushkelowna.github.io/java-contract-testing/) says what to do about each one.
- The changes were chosen to cover common kinds of API change. The numbers describe these
  30 changes, not every change a team could make.

The changes are in [`changes.yaml`](changes.yaml), the results in
[`results/experiment.json`](results/experiment.json). CI repeats the experiment on every pull request
and fails if anything comes out differently.

## The services

```mermaid
flowchart TD
  notice[notice-service<br>reminder emails] --> loan[loan-service<br>loans and late fees]
  notice --> catalog[catalog-service<br>books and copies]
  notice --> member[member-service<br>members and limits]
  loan --> catalog
  loan --> member
```

Java 21 and [Javalin](https://javalin.io). They share no code, as separate teams would not.

## The tests

| Tests | Tool | Question they answer |
| --- | --- | --- |
| [API tests](services/loan-service/src/test/java/io/github/khushkelowna/library/loan/LoanApiTest.java) | REST Assured, JUnit 5 | Does this service do what its team says? |
| [Consumer contracts](services/notice-service/src/test/java/io/github/khushkelowna/library/notice/LoanContractTest.java) | Pact | What exactly does this service need from the others? |
| [Provider contracts](services/loan-service/src/test/java/io/github/khushkelowna/library/loan/ProviderContractTest.java) | Pact | Does this service still give the others what they need? |
| [Journeys](journeys/src/test/java/io/github/khushkelowna/library/journeys/LibraryJourneyTest.java) | REST Assured, real processes | Can a reader borrow a book and get the right reminder? |

## The release check

Services are never released at the same moment, so testing the new versions together is not enough.
The [release check](release-check/src/main/java/io/github/khushkelowna/library/release/ReleaseCheck.java)
compares a pull request with its base branch, runs the contracts for every mix of old and new that
would exist on the way, and gives one of three answers:

- **Safe to release.** Nobody breaks, in any order.
- **Safe in this order.** For example the membership team adds a field, and then the notices team uses it.
- **Do not release.** Whatever goes first, something breaks. The report names the team, the request and the field.

It also says when a change is safer than it looks. Removing a field is fine if no contract reads it.

Many teams use a Pact Broker for this. Here the contracts are committed to the repository, so the
example needs no server and costs nothing.

## Run it

You need Java 21 and Maven.

```sh
mvn package                                                      # build and run every test
java -jar release-check/target/release-check.jar experiment --only rename-title
java -jar release-check/target/release-check.jar site            # the results page, in dist/
```

To check your own change, build the released version in a second folder and compare:

```sh
git worktree add ../released main && (cd ../released && mvn package -DskipTests)
mvn clean package && java -jar release-check/target/release-check.jar contracts
java -jar release-check/target/release-check.jar check --released ../released
```

Every rule is in [`docs/requirements.md`](docs/requirements.md), and every test names the rule it
covers. How Claude Code works in this repository is in [`CLAUDE.md`](CLAUDE.md).

All data is made up. The page uses the fonts Zilla Slab and Public Sans under the SIL Open Font License.
