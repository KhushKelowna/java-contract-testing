package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReleaseCheckTest {
  private static final Pair PAIR = new Pair("shop", Version.RELEASED, "stock", Version.NEW);
  private static final Contract CONTRACT =
      new Contract("shop", "stock", List.of("a count", "an order"), Path.of("shop-stock.json"));

  @TempDir private Path directory;

  @Test
  @DisplayName("REQ-REL-004: reports the examples that fail")
  void reportsProblems() throws IOException {
    TestReport report =
        new TestReport(
            List.of(
                new TestReport.TestCase("shop - a count", "It broke"),
                new TestReport.TestCase("shop - an order", null)));

    PairResult result = ReleaseCheck.toResult(PAIR, CONTRACT, report);

    assertThat(result.passed()).isFalse();
    assertThat(result.examples()).isEqualTo(2);
    assertThat(result.problems())
        .containsExactly(new PairResult.Problem("a count", List.of("It broke")));
  }

  @Test
  @DisplayName("REQ-REL-005: never passes when some examples were not checked")
  void refusesPartialCheck() {
    TestReport report = new TestReport(List.of(new TestReport.TestCase("shop - a count", null)));

    assertThatThrownBy(() -> ReleaseCheck.toResult(PAIR, CONTRACT, report))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("1 of 2 examples");
  }

  @Test
  @DisplayName("REQ-REL-001: two identical versions need no check")
  void nothingChanged() throws IOException {
    ReleaseCheck.Outcome outcome = ReleaseCheck.run(version("old", "a", 1), version("new", "a", 1));

    assertThat(outcome.changed()).isEmpty();
    assertThat(outcome.pairs()).isEmpty();
  }

  @Test
  @DisplayName("REQ-REL-006: a new contract with a service that is not in production is blocked")
  void providerNotReleased() throws IOException {
    Workspace released = version("old", "a", 1);
    Workspace candidate = version("new", "a", 1);
    contract(candidate, "stock", "price", 1);

    ReleaseCheck.Outcome outcome = ReleaseCheck.run(released, candidate);

    assertThat(outcome.changed()).containsExactly("stock");
    assertThat(outcome.plan().blocked()).isTrue();
    assertThat(outcome.pairs().getFirst().problems().getFirst().details().getFirst())
        .contains("price is not in production yet");
  }

  @Test
  @DisplayName("REQ-REL-005: stops when a service was not built, instead of passing it")
  void notBuilt() throws IOException {
    Workspace released = version("old", "a", 1);
    Workspace candidate = version("new", "b", 1);

    assertThatThrownBy(() -> ReleaseCheck.run(released, candidate))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("is not built");
  }

  private Workspace version(String name, String code, int examples) throws IOException {
    Workspace workspace = new Workspace(directory.resolve(name));
    for (String service : List.of("shop", "stock")) {
      Files.createDirectories(workspace.service(service).resolve("src/main"));
      Files.writeString(workspace.service(service).resolve("pom.xml"), "");
    }
    Files.writeString(workspace.service("stock").resolve("src/main/Stock.java"), code);
    contract(workspace, "shop", "stock", examples);
    return workspace;
  }

  private static void contract(Workspace workspace, String consumer, String provider, int examples)
      throws IOException {
    Files.createDirectories(workspace.contracts());
    String example = "{\"description\": \"a count\"}";
    Files.writeString(
        workspace.contracts().resolve(consumer + "-" + provider + ".json"),
        """
        {"consumer": {"name": "%s"}, "provider": {"name": "%s"}, "interactions": [%s]}
        """
            .formatted(
                consumer,
                provider,
                String.join(",", java.util.Collections.nCopies(examples, example))));
  }
}
