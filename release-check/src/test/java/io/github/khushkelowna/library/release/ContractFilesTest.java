package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContractFilesTest {
  @Test
  @DisplayName("REQ-CON-002: the same needs always give the same file")
  void normalises() throws IOException {
    String one =
        """
        {"interactions": [
          {"description": "b", "key": "1", "comments": {"testname": "x"}},
          {"description": "a", "key": "2"}],
         "metadata": {"pact-jvm": {"version": "1"}, "pactSpecification": {"version": "4.0"}}}
        """;
    String other =
        """
        {"interactions": [{"description": "a"}, {"description": "b"}],
         "metadata": {"pact-jvm": {"version": "2"}, "pactSpecification": {"version": "4.0"}}}
        """;

    assertThat(ContractFiles.normalise(one))
        .isEqualTo(ContractFiles.normalise(other))
        .doesNotContain("testname", "pact-jvm");
  }

  @Test
  @DisplayName("REQ-EXP-002: a changed consumer replaces only its own contracts")
  void replacesOwnContracts(@TempDir Path directory) throws IOException {
    Workspace workspace = new Workspace(directory);
    Path written = workspace.service("shop").resolve("target/pacts");
    Files.createDirectories(written);
    Files.createDirectories(workspace.contracts());
    Files.writeString(workspace.contracts().resolve("shop-old.json"), contract("shop", "old"));
    Files.writeString(workspace.contracts().resolve("mail-stock.json"), contract("mail", "stock"));
    Files.writeString(written.resolve("shop-stock.json"), contract("shop", "stock"));

    ContractFiles.publish(workspace, List.of("shop"));

    assertThat(ContractFiles.published(workspace))
        .containsOnlyKeys("mail-stock.json", "shop-stock.json")
        .containsEntry("mail-stock.json", contract("mail", "stock"));

    ContractFiles.clearWritten(workspace, List.of("shop"));
    assertThat(written).doesNotExist();
  }

  private static String contract(String consumer, String provider) {
    return """
        {"consumer": {"name": "%s"}, "provider": {"name": "%s"},
         "interactions": [{"description": "a"}], "metadata": {}}
        """
        .formatted(consumer, provider);
  }
}
