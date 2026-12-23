package io.github.khushkelowna.library.release;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** A checked-out and built version of this repository. */
public record Workspace(Path root) {
  static final String PROVIDER_TEST = "ProviderContractTest";

  public Workspace {
    root = root.toAbsolutePath().normalize();
  }

  Path service(String name) {
    return root.resolve("services").resolve(name);
  }

  Path contracts() {
    return root.resolve("contracts");
  }

  List<String> services() throws IOException {
    if (!Files.isDirectory(root.resolve("services"))) {
      return List.of();
    }
    try (Stream<Path> directories = Files.list(root.resolve("services"))) {
      return directories
          .filter(directory -> Files.exists(directory.resolve("pom.xml")))
          .map(directory -> directory.getFileName().toString())
          .sorted()
          .toList();
    }
  }

  /** catalog-service keeps its classes in the package io.github.khushkelowna.library.catalog. */
  static String providerTest(String service) {
    return "io.github.khushkelowna.library.%s.%s"
        .formatted(service.replace("-service", ""), PROVIDER_TEST);
  }
}
