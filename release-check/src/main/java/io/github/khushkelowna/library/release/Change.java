package io.github.khushkelowna.library.release;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One change from {@code changes.yaml}. */
public record Change(
    @JsonProperty(required = true) String id,
    @JsonProperty(required = true) Kind kind,
    @JsonProperty(required = true) String title,
    @JsonProperty(required = true) List<String> services,
    @JsonProperty(required = true) String story,
    @JsonProperty(required = true) String impact,
    String hurts,
    String why,
    String instead,
    @JsonProperty(required = true) List<Edit> edits) {

  /** What the change does to readers, and what the contract check should make of it. */
  public enum Kind {
    @JsonProperty("breaking")
    BREAKING,
    @JsonProperty("harmless")
    HARMLESS,
    @JsonProperty("blind-spot")
    BLIND_SPOT;

    boolean hurts() {
      return this != HARMLESS;
    }

    boolean shouldBeBlocked() {
      return this == BREAKING;
    }
  }

  /** Replaces a piece of text that must occur exactly {@code times} times (once by default). */
  public record Edit(
      @JsonProperty(required = true) String file,
      @JsonProperty(required = true) String find,
      @JsonProperty(required = true) String replace,
      Integer times) {

    String applyTo(String text) {
      int expected = times == null ? 1 : times;
      int found = count(text);
      if (find.isEmpty() || found != expected) {
        throw new IllegalArgumentException(
            "Expected \"%s\" %d time(s) in %s, but found it %d time(s)"
                .formatted(find, expected, file, found));
      }
      return text.replace(find, replace);
    }

    private int count(String text) {
      int count = 0;
      for (int at = text.indexOf(find); at >= 0 && !find.isEmpty(); ) {
        count++;
        at = text.indexOf(find, at + find.length());
      }
      return count;
    }

    boolean isProductionCode() {
      return file.contains("/src/main/");
    }
  }

  private record Catalogue(@JsonProperty(required = true) List<Change> changes) {}

  static List<Change> parse(String yaml) throws IOException {
    ObjectMapper mapper =
        YAMLMapper.builder().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    List<Change> changes = mapper.readValue(yaml, Catalogue.class).changes();
    Set<String> ids = new HashSet<>();
    for (Change change : changes) {
      // The id becomes the name of a directory.
      if (!change.id().matches("[a-z0-9-]+")) {
        throw new IOException("\"%s\" is not a valid id".formatted(change.id()));
      }
      if (!ids.add(change.id())) {
        throw new IOException("Two changes are called " + change.id());
      }
      if (change.kind() == Kind.BLIND_SPOT
          && (change.hurts() == null || change.why() == null || change.instead() == null)) {
        throw new IOException(change.id() + " needs a hurts, a why and an instead");
      }
      for (Edit edit : change.edits()) {
        if (change.services().stream().noneMatch(s -> edit.file().startsWith("services/" + s))) {
          throw new IOException(change.id() + " edits " + edit.file() + ", which it does not list");
        }
      }
    }
    return changes;
  }
}
