package io.github.khushkelowna.library.release;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** The command and its {@code --name value} options. An option without a value is a switch. */
record Options(String command, Map<String, String> values) {
  static Options parse(String[] args) {
    if (args.length == 0) {
      throw new IllegalArgumentException("A command is required");
    }
    Map<String, String> values = new TreeMap<>();
    for (int i = 1; i < args.length; i++) {
      if (!args[i].startsWith("--")) {
        throw new IllegalArgumentException("Unexpected argument: " + args[i]);
      }
      boolean hasValue = i + 1 < args.length && !args[i + 1].startsWith("--");
      values.put(args[i].substring(2), hasValue ? args[++i] : "");
    }
    return new Options(args[0], values);
  }

  void allow(String... names) {
    for (String name : values.keySet()) {
      if (!List.of(names).contains(name)) {
        throw new IllegalArgumentException("Unknown option: --" + name);
      }
    }
  }

  boolean has(String name) {
    return values.containsKey(name);
  }

  Optional<String> get(String name) {
    return Optional.ofNullable(values.get(name)).filter(value -> !value.isEmpty());
  }

  String require(String name) {
    return get(name).orElseThrow(() -> new IllegalArgumentException("--" + name + " is required"));
  }

  int number(String name, int fallback) {
    try {
      int number = get(name).map(Integer::parseInt).orElse(fallback);
      if (number < 1) {
        throw new IllegalArgumentException("--" + name + " must be at least 1");
      }
      return number;
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("--" + name + " must be a number", e);
    }
  }
}
