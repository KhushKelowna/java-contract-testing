package io.github.khushkelowna.library.member;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Members held in memory. All names and addresses are made up. */
public final class MemberStore {
  static final int DEFAULT_LOAN_LIMIT = 3;

  private final Map<String, Member> members = new TreeMap<>();

  public static MemberStore withDemoMembers() {
    MemberStore store = new MemberStore();
    store.put(new Member("m1", "Ana Reyes", "ana@example.com", MemberStatus.ACTIVE, 3));
    store.put(new Member("m2", "Ben Okafor", "ben@example.com", MemberStatus.SUSPENDED, 3));
    store.put(new Member("m3", "Chloe Tran", "chloe@example.com", MemberStatus.ACTIVE, 10));
    store.put(new Member("m4", "Dev Malik", "dev@example.com", MemberStatus.ACTIVE, 1));
    return store;
  }

  public synchronized void put(Member member) {
    members.put(member.id(), member);
  }

  public synchronized void clear() {
    members.clear();
  }

  public synchronized Optional<Member> find(String id) {
    return Optional.ofNullable(members.get(id));
  }

  public synchronized Member register(String name, String email) {
    Member member =
        new Member(
            "m" + (members.size() + 1), name, email, MemberStatus.ACTIVE, DEFAULT_LOAN_LIMIT);
    put(member);
    return member;
  }

  public synchronized Optional<Member> changeStatus(String id, MemberStatus status) {
    Optional<Member> changed = find(id).map(member -> member.withStatus(status));
    changed.ifPresent(this::put);
    return changed;
  }
}
