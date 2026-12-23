package io.github.khushkelowna.library.release;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** One contract file: what a consumer needs from a provider, as a list of example requests. */
public record Contract(String consumer, String provider, List<String> interactions, Path file) {
  private static final ObjectMapper JSON = new ObjectMapper();

  static Contract parse(String text, Path file) throws IOException {
    JsonNode root = JSON.readTree(text);
    String consumer = root.path("consumer").path("name").asText();
    String provider = root.path("provider").path("name").asText();
    List<String> interactions = new ArrayList<>();
    root.path("interactions").forEach(item -> interactions.add(item.path("description").asText()));
    if (consumer.isEmpty() || provider.isEmpty() || interactions.isEmpty()) {
      throw new IOException(
          file + " is not a contract: it needs a consumer, a provider and examples");
    }
    return new Contract(consumer, provider, List.copyOf(interactions), file);
  }

  static List<Contract> loadAll(Path directory) throws IOException {
    if (!Files.isDirectory(directory)) {
      return List.of();
    }
    List<Contract> contracts = new ArrayList<>();
    try (Stream<Path> files = Files.list(directory)) {
      for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
        contracts.add(parse(Files.readString(file), file));
      }
    }
    return contracts;
  }
}
