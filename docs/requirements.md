# Requirements

Tests name the requirement they cover. Change this file first when behaviour changes.

## The services

Four small services of a made-up library, each owned by a different team.

| Service | Owns | Asks |
| --- | --- | --- |
| catalog-service | books and copies | nobody |
| member-service | members, their status and loan limit | nobody |
| loan-service | loans, due dates and late fees | catalog-service, member-service |
| notice-service | reminder emails | loan-service, member-service, catalog-service |

### REQ-CAT: catalog-service

- **REQ-CAT-001** `GET /books/{id}` returns a book with its title, author, shelf, copies available and loan period in days.
- **REQ-CAT-002** Every request for a book that does not exist gets 404 and `BOOK_NOT_FOUND`.
- **REQ-CAT-003** `GET /books` lists every book. `available=true` lists only books with a copy on the shelf.
- **REQ-CAT-004** `POST /books/{id}/checkouts` takes a copy (201) and `POST /books/{id}/checkins` puts it back (200).
- **REQ-CAT-005** A checkout gets 409 and `NO_COPIES` when every copy is on loan.
- **REQ-CAT-006** Two readers can never take the same last copy.

### REQ-MEM: member-service

- **REQ-MEM-001** `GET /members/{id}` returns a member with their name, email address, status and loan limit.
- **REQ-MEM-002** A request for a member that does not exist gets 404 and `MEMBER_NOT_FOUND`.
- **REQ-MEM-003** `POST /members` registers an active member with a loan limit of 3.
- **REQ-MEM-004** A registration without a name and a valid email address gets 400.
- **REQ-MEM-005** `PUT /members/{id}/status` changes the status. An unknown status gets 400.

### REQ-LOAN: loan-service

- **REQ-LOAN-001** `POST /loans` lends a book until the catalog's loan period ends.
- **REQ-LOAN-002** A refused loan says why: unknown member or book (404), member suspended, loan limit reached or no copies left (409), another service unusable (502).
- **REQ-LOAN-003** A request without a valid member id and book id gets 400.
- **REQ-LOAN-004** `POST /loans/{id}/return` frees the copy. Returning a book twice gets 409.
- **REQ-LOAN-005** `GET /loans?dueBefore={day}` lists open loans due before that day, not on it, longest overdue first.
- **REQ-LOAN-006** A request for a loan that does not exist gets 404.
- **REQ-LOAN-007** The late fee is 25 cents for each day after the due date, until the book is returned.

### REQ-NOTE: notice-service

- **REQ-NOTE-001** `GET /reminders?on={day}` writes one reminder for each late loan, with the book, the due date and the fee.
- **REQ-NOTE-002** It writes nothing when no book is late.
- **REQ-NOTE-003** A missing or invalid day gets 400.
- **REQ-NOTE-004** It answers 502 when another service cannot be used.
- **REQ-NOTE-005** Fees are shown in dollars and cents.

## REQ-CON: contracts

- **REQ-CON-001** Each consumer records what it needs from each provider by running its real client against a Pact mock server. It asks only for fields it reads.
- **REQ-CON-002** The recorded contracts are committed in `contracts/`. CI fails when they differ from what the consumer tests write. The same needs always give the same file.
- **REQ-CON-003** Each provider replays every contract that names it against the real service.

## REQ-JRN: journeys

Run with all four services started from their jars, each in its own process.

- **REQ-JRN-001** A reader borrows a book and brings it back.
- **REQ-JRN-002** The last copy goes to one reader, and the next one is told why not.
- **REQ-JRN-003** A suspended reader, a reader at their limit and an unknown reader are told why they may not borrow.
- **REQ-JRN-004** A reader with a higher limit can borrow another book.
- **REQ-JRN-005** Exactly the readers with late books get a reminder, with the right fee.

## REQ-REL: the release check

- **REQ-REL-001** It compares the released version (the base branch) with the new one. A service changed when its production code or one of its contracts changed.
- **REQ-REL-002** For every mix of released and new services that can exist during the release, it checks each contract where one side is new: the consumer's contract in its version against the provider in its version.
- **REQ-REL-003** Services are released one at a time. The verdict is safe (every order works), safe in one order (which it names) or blocked (no order works).
- **REQ-REL-004** It names each broken pair of services, the example request and every mismatch.
- **REQ-REL-005** It never passes what it did not check. A crashed test, a missing report, a service that was not built or an example that did not run stops it.
- **REQ-REL-006** A contract with a service that is not in production is blocked until that service is released.

An unchanged provider is checked with the newest copy of its contract test, because that copy knows
how to set up examples that a consumer has just added.

## REQ-EXP: the experiment

- **REQ-EXP-001** `changes.yaml` lists realistic changes as exact edits, including the edits the team would make to its own tests. An edit that no longer fits the code fails the build.
- **REQ-EXP-002** For each change, in a copy of the repository: the changed services' own tests must pass, then the release check runs, then the journeys run with one new service at a time next to the released ones.
- **REQ-EXP-003** The journeys decide whether a change hurts anyone. A result must match the change's `kind`: `breaking` hurts and is blocked, `harmless` does neither, `blind-spot` hurts and is not blocked.
- **REQ-EXP-004** Results are committed in `results/experiment.json`, and CI fails when a new run differs. Published numbers are counted from that file, by what the journeys measured.

## REQ-SITE: the results page

- **REQ-SITE-001** The page is built from `changes.yaml` and `results/experiment.json`. It contains no number typed by hand.
- **REQ-SITE-002** It shows the blind spots as clearly as the catches.
- **REQ-SITE-003** It works with a keyboard, on a phone, in light and dark, and without loading anything from another site.

## REQ-CLI and REQ-CI

- **REQ-CLI-001** The command line refuses commands, options and values it does not understand.
- **REQ-CI-001** Every pull request runs formatting, all tests, the contract freshness check and the experiment.
- **REQ-CI-002** Every pull request gets the release check against its base branch, with the report in the job summary.
- **REQ-CI-003** A push to `main` publishes the results page.
