package io.github.khushkelowna.library.release;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** Reads the report the JUnit console writes. */
public record TestReport(List<TestCase> tests) {
  private static final Pattern DISPLAY_NAME = Pattern.compile("(?m)^display-name: (.*)$");
  private static final Pattern PACT_DETAIL = Pattern.compile("(?m)^\\s*\\d+\\.\\d+\\) (.+)$");

  /** One test and, if it failed, why. {@code failure} is null for a test that passed. */
  public record TestCase(String name, String failure) {
    boolean passed() {
      return failure == null;
    }

    /** The mismatches Pact lists, or the first line of the message when it lists none. */
    List<String> details() {
      if (failure == null) {
        return List.of();
      }
      List<String> details = new ArrayList<>();
      Matcher matcher = PACT_DETAIL.matcher(failure);
      while (matcher.find()) {
        details.add(matcher.group(1).strip());
      }
      return details.isEmpty() ? List.of(failure.strip().lines().findFirst().orElse("")) : details;
    }
  }

  static TestReport parse(String xml) throws IOException {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      NodeList nodes =
          factory
              .newDocumentBuilder()
              .parse(new InputSource(new StringReader(xml)))
              .getElementsByTagName("testcase");
      List<TestCase> tests = new ArrayList<>();
      for (int i = 0; i < nodes.getLength(); i++) {
        tests.add(toTestCase((Element) nodes.item(i)));
      }
      return new TestReport(List.copyOf(tests));
    } catch (ParserConfigurationException | SAXException e) {
      throw new IOException("The test report cannot be read", e);
    }
  }

  private static TestCase toTestCase(Element test) {
    String failure = null;
    for (String kind : List.of("failure", "error")) {
      NodeList found = test.getElementsByTagName(kind);
      if (found.getLength() > 0) {
        failure = ((Element) found.item(0)).getAttribute("message");
      }
    }
    return new TestCase(displayName(test), failure);
  }

  /** The last part of "JUnit Jupiter > SomeTest > a test > one invocation of it". */
  private static String displayName(Element test) {
    Matcher matcher = DISPLAY_NAME.matcher(test.getTextContent());
    String path = test.getAttribute("name");
    while (matcher.find()) {
      path = matcher.group(1);
    }
    return path.substring(path.lastIndexOf(" > ") < 0 ? 0 : path.lastIndexOf(" > ") + 3);
  }

  List<TestCase> failures() {
    return tests.stream().filter(test -> !test.passed()).toList();
  }
}
