package io.github.khushkelowna.library.release;

/** Which build of a service is meant. */
public enum Version {
  /** What runs in production today: the base branch. */
  RELEASED,
  /** What the pull request wants to release. */
  NEW
}
