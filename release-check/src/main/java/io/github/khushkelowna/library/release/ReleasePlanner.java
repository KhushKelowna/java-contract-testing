package io.github.khushkelowna.library.release;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Finds an order in which services can be released one at a time without breaking anything on the
 * way. Services never switch at the same moment, so every step on the way has to work.
 */
public final class ReleasePlanner {
  /** Decides whether production works while exactly these services run their new version. */
  @FunctionalInterface
  public interface StepCheck<E extends Exception> {
    boolean works(Set<String> released) throws E;
  }

  private ReleasePlanner() {}

  public static <E extends Exception> ReleasePlan plan(Set<String> changed, StepCheck<E> check)
      throws E {
    if (changed.isEmpty()) {
      return new ReleasePlan(ReleasePlan.Verdict.NOTHING_TO_RELEASE, List.of());
    }
    Map<Set<String>, Boolean> known = new HashMap<>();
    List<List<String>> orders = orders(List.copyOf(new TreeSet<>(changed)));
    List<List<String>> working = new ArrayList<>();
    for (List<String> order : orders) {
      if (works(order, check, known)) {
        working.add(order);
      }
    }
    if (working.isEmpty()) {
      return new ReleasePlan(ReleasePlan.Verdict.BLOCKED, List.of());
    }
    return new ReleasePlan(
        working.size() == orders.size()
            ? ReleasePlan.Verdict.SAFE
            : ReleasePlan.Verdict.SAFE_IN_ORDER,
        working.getFirst());
  }

  private static <E extends Exception> boolean works(
      List<String> order, StepCheck<E> check, Map<Set<String>, Boolean> known) throws E {
    Set<String> released = new TreeSet<>();
    for (String service : order) {
      released.add(service);
      Set<String> step = Set.copyOf(released);
      if (!known.containsKey(step)) {
        known.put(step, check.works(step));
      }
      if (!known.get(step)) {
        return false;
      }
    }
    return true;
  }

  private static List<List<String>> orders(List<String> services) {
    if (services.size() <= 1) {
      return List.of(services);
    }
    List<List<String>> orders = new ArrayList<>();
    for (String first : services) {
      List<String> rest = services.stream().filter(service -> !service.equals(first)).toList();
      for (List<String> tail : orders(rest)) {
        List<String> order = new ArrayList<>(List.of(first));
        order.addAll(tail);
        orders.add(List.copyOf(order));
      }
    }
    return orders;
  }
}
