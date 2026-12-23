package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChangeTest {
  private static final String VALID =
      """
      changes:
        - id: one
          kind: breaking
          title: A title
          services: [stock]
          story: A story
          impact: An impact
          edits:
            - {file: services/stock/src/main/A.java, find: a, replace: b}
      """;

  @Test
  @DisplayName("REQ-EXP-001: every edit in changes.yaml still fits the code")
  void realCatalogueFits() throws IOException {
    Path root = Path.of("..");
    List<Change> changes = Change.parse(Files.readString(root.resolve("changes.yaml")));

    assertThat(changes).hasSizeGreaterThanOrEqualTo(30);
    for (Change change : changes) {
      Map<String, String> files = new HashMap<>();
      for (Change.Edit edit : change.edits()) {
        String text = files.get(edit.file());
        text = text == null ? Files.readString(root.resolve(edit.file())) : text;
        files.put(edit.file(), edit.applyTo(text));
      }
    }
  }

  @ParameterizedTest(name = "{0} becomes {1}")
  @CsvSource({
    "id: one, id: ''",
    "kind: breaking, kind: unknown",
    "kind: breaking, kind: blind-spot",
    "title: A title, name: A title",
    "'title: A title', ''",
    "services/stock/, services/shop/"
  })
  @DisplayName("REQ-EXP-001: refuses a change that is not described properly")
  void refusesInvalidChange(String from, String to) {
    assertThatThrownBy(() -> Change.parse(VALID.replace(from, to))).isInstanceOf(IOException.class);
  }

  @Test
  @DisplayName("REQ-EXP-001: refuses two changes with the same id")
  void refusesDuplicate() {
    String twice = VALID + VALID.replace("changes:\n", "");

    assertThatThrownBy(() -> Change.parse(twice)).hasMessageContaining("Two changes");
  }

  @Test
  @DisplayName("REQ-EXP-001: an edit must fit exactly as often as it says")
  void countsMatches() {
    assertThat(new Change.Edit("f", "a", "b", 2).applyTo("a a")).isEqualTo("b b");
    assertThatThrownBy(() -> new Change.Edit("f", "a", "b", null).applyTo("a a"))
        .hasMessageContaining("found it 2 time(s)");
    assertThatThrownBy(() -> new Change.Edit("f", "", "b", null).applyTo("a"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
