package io.github.khushkelowna.library.release;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Publishes the contracts that the consumer tests wrote to {@code contracts/}. */
final class ContractFiles {
  private static final ObjectMapper JSON =
      JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

  private ContractFiles() {}

  /**
   * The same contract always gives the same text: examples are sorted, and the Pact version and the
   * test that wrote an example are left out, because they say nothing about what is needed.
   */
  static String normalise(String text) throws IOException {
    ObjectNode root = (ObjectNode) JSON.readTree(text);
    ((ObjectNode) root.path("metadata")).remove("pact-jvm");
    ArrayNode interactions = (ArrayNode) root.path("interactions");
    List<JsonNode> sorted = new ArrayList<>();
    interactions.forEach(
        interaction -> {
          ((ObjectNode) interaction).remove(List.of("comments", "key"));
          sorted.add(interaction);
        });
    sorted.sort(Comparator.comparing(interaction -> interaction.path("description").asText()));
    interactions.removeAll();
    interactions.addAll(sorted);
    return JSON.writeValueAsString(root) + "\n";
  }

  /** Every contract the last test run wrote, by file name. */
  static TreeMap<String, String> written(Workspace workspace) throws IOException {
    return written(workspace, workspace.services());
  }

  private static TreeMap<String, String> written(Workspace workspace, List<String> services)
      throws IOException {
    TreeMap<String, String> contracts = new TreeMap<>();
    for (String service : services) {
      Path directory = workspace.service(service).resolve("target/pacts");
      if (Files.isDirectory(directory)) {
        try (Stream<Path> files = Files.list(directory)) {
          for (Path file : files.toList()) {
            contracts.put(file.getFileName().toString(), normalise(Files.readString(file)));
          }
        }
      }
    }
    return contracts;
  }

  static TreeMap<String, String> published(Workspace workspace) throws IOException {
    TreeMap<String, String> contracts = new TreeMap<>();
    for (Contract contract : Contract.loadAll(workspace.contracts())) {
      contracts.put(contract.file().getFileName().toString(), Files.readString(contract.file()));
    }
    return contracts;
  }

  /** Forgets what an earlier test run wrote. Pact would add to those files, not replace them. */
  static void clearWritten(Workspace workspace, List<String> consumers) throws IOException {
    for (String consumer : consumers) {
      Trees.delete(workspace.service(consumer).resolve("target/pacts"));
    }
  }

  /** Replaces the published contracts of these consumers, and leaves those of others alone. */
  static void publish(Workspace workspace, List<String> consumers) throws IOException {
    for (Contract contract : Contract.loadAll(workspace.contracts())) {
      if (consumers.contains(contract.consumer())) {
        Files.delete(contract.file());
      }
    }
    write(workspace, written(workspace, consumers));
  }

  static void publish(Workspace workspace) throws IOException {
    TreeMap<String, String> written = written(workspace);
    if (written.isEmpty()) {
      throw new IOException("No contracts were written. Run the consumer tests first");
    }
    Trees.delete(workspace.contracts());
    write(workspace, written);
  }

  private static void write(Workspace workspace, TreeMap<String, String> contracts)
      throws IOException {
    Files.createDirectories(workspace.contracts());
    for (var contract : contracts.entrySet()) {
      Files.writeString(workspace.contracts().resolve(contract.getKey()), contract.getValue());
    }
  }
}
