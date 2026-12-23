package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SiteTest {
  @Test
  @DisplayName("REQ-SITE-001: shows an edit as whole lines")
  void showsWholeLines() {
    Change.Edit edit = new Change.Edit("A.java", "title", "name", 2);

    assertThat(Site.diff(edit, "class A {\n    String title;\n    int title;\n}\n"))
        .isEqualTo(new Site.Diff("A.java", List.of("String title;"), List.of("String name;")));
  }

  @Test
  @DisplayName("REQ-SITE-001: leaves out lines that an edit does not change")
  void showsOnlyTheChange() {
    Change.Edit edit = new Change.Edit("A.java", "  int a;", "  int b;\n  int a;", null);

    assertThat(Site.diff(edit, "class A {\n  int a;\n}\n"))
        .isEqualTo(new Site.Diff("A.java", List.of(), List.of("int b;")));
  }

  @Test
  @DisplayName("REQ-SITE-001: text in the data cannot end the script it is in")
  void escapesData() throws IOException {
    Scoreboard score = new Scoreboard(0, 0, 0, 0, 0, 0);
    Site.Item item =
        new Site.Item(
            "a",
            Change.Kind.HARMLESS,
            "</script><b>",
            List.of(),
            "",
            "",
            null,
            null,
            null,
            List.of(),
            false,
            List.of(),
            List.of(),
            List.of(),
            List.of());

    assertThat(Site.render("<script>{{DATA}}</script>", new Site.Data(score, List.of(item))))
        .contains("\\u003c/script>")
        .containsOnlyOnce("</script>");
  }
}
