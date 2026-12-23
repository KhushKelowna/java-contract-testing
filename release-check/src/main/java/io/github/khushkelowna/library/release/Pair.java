package io.github.khushkelowna.library.release;

/** One consumer and one provider that would run side by side, each in one of its two versions. */
public record Pair(
    String consumer, Version consumerVersion, String provider, Version providerVersion) {

  @Override
  public String toString() {
    return "%s %s with %s %s"
        .formatted(label(consumerVersion), consumer, label(providerVersion), provider);
  }

  static String label(Version version) {
    return version == Version.NEW ? "new" : "released";
  }
}
