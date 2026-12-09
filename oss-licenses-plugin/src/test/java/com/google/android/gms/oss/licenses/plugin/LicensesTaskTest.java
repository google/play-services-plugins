/**
 * Copyright 2018-2026 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */

package com.google.android.gms.oss.licenses.plugin;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.core.Is.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.gson.Gson;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

/** Tests for {@link LicensesTask} */
@RunWith(JUnit4.class)
public class LicensesTaskTest {

  private static final Charset UTF_8 = StandardCharsets.UTF_8;
  private static final String BASE_DIR = "src/test/resources";
  private static final String LINE_BREAK = System.getProperty("line.separator");
  @Rule
  public TemporaryFolder temporaryFolder = new TemporaryFolder();
  private Project project;
  private LicensesTask licensesTask;

  @Before
  public void setUp() throws IOException {
    File projectDir = temporaryFolder.newFolder();
    File outputDir = temporaryFolder.newFolder();

    project = ProjectBuilder.builder().withProjectDir(projectDir).build();
    licensesTask = project.getTasks().create("generateLicenses", LicensesTask.class);

    licensesTask.getGeneratedDirectory().set(outputDir);
  }

  @Test
  public void testInitOutputDir() throws IOException {
    licensesTask.initOutputDir();

    File rawResourceDir = new File(licensesTask.getGeneratedDirectory().get().getAsFile(), "raw");
    assertTrue(rawResourceDir.exists());

    File licenses = new File(rawResourceDir, "third_party_licenses");
    assertTrue(licenses.exists());
    assertEquals(0, Files.size(licenses.toPath()));

    File licensesMetadata = new File(rawResourceDir, "third_party_license_metadata");
    assertTrue(licensesMetadata.exists());
    assertEquals(0, Files.size(licensesMetadata.toPath()));
  }

  @Test
  public void testAddLicensesFromPom() throws IOException {
    File deps1 = getResourceFile("dependencies/groupA/deps1.pom");
    String name1 = "deps1";
    String group1 = "groupA";
    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(deps1, group1, name1);

    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    String expected = "http://www.opensource.org/licenses/mit-license.php" + LINE_BREAK;
    assertTrue(licensesTask.licensesMap.containsKey("groupA:deps1"));
    assertEquals(expected, content);
  }

  @Test
  public void testAddLicensesFromPom_withoutDuplicate() throws IOException {
    licensesTask.initOutputDir();

    File deps1 = getResourceFile("dependencies/groupA/deps1.pom");
    String name1 = "deps1";
    String group1 = "groupA";
    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(deps1, group1, name1);

    File deps2 = getResourceFile("dependencies/groupB/bcd/deps2.pom");
    String name2 = "deps2";
    String group2 = "groupB";
    licensesTask.addLicensesFromPom(deps2, group2, name2);

    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    String expected =
        "http://www.opensource.org/licenses/mit-license.php"
            + LINE_BREAK
            + "https://www.apache.org/licenses/LICENSE-2.0"
            + LINE_BREAK;

    assertThat(licensesTask.licensesMap.size(), is(2));
    assertTrue(licensesTask.licensesMap.containsKey("groupA:deps1"));
    assertTrue(licensesTask.licensesMap.containsKey("groupB:deps2"));
    assertEquals(expected, content);
  }

  @Test
  public void testAddLicensesFromPom_withMultiple() throws IOException {
    File deps1 = getResourceFile("dependencies/groupA/deps1.pom");
    String name1 = "deps1";
    String group1 = "groupA";
    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(deps1, group1, name1);

    File deps2 = getResourceFile("dependencies/groupE/deps5.pom");
    String name2 = "deps5";
    String group2 = "groupE";
    licensesTask.addLicensesFromPom(deps2, group2, name2);

    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    String expected =
        "http://www.opensource.org/licenses/mit-license.php"
            + LINE_BREAK
            + "https://www.apache.org/licenses/LICENSE-2.0"
            + LINE_BREAK;

    assertThat(licensesTask.licensesMap.size(), is(3));
    assertTrue(licensesTask.licensesMap.containsKey("groupA:deps1"));
    assertTrue(licensesTask.licensesMap.containsKey("groupE:deps5 MIT License"));
    assertTrue(licensesTask.licensesMap.containsKey("groupE:deps5 Apache License 2.0"));
    assertEquals(expected, content);
  }

  @Test
  public void testAddLicensesFromPom_withDuplicate() throws IOException {
    File deps1 = getResourceFile("dependencies/groupA/deps1.pom");
    String name1 = "deps1";
    String group1 = "groupA";
    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(deps1, group1, name1);

    File deps2 = getResourceFile("dependencies/groupA/deps1.pom");
    String name2 = "deps1";
    String group2 = "groupA";
    licensesTask.addLicensesFromPom(deps2, group2, name2);

    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    String expected = "http://www.opensource.org/licenses/mit-license.php" + LINE_BREAK;

    assertThat(licensesTask.licensesMap.size(), is(1));
    assertTrue(licensesTask.licensesMap.containsKey("groupA:deps1"));
    assertEquals(expected, content);
  }

  /**
   * A POM {@code <name>} is attacker-controlled. No line break encoding that survives an XML
   * parser may forge an extra record in the line-delimited metadata file.
   */
  @Test
  public void testAddLicensesFromPom_sanitizesNewlinesInName() throws IOException {
    File deps7 = getResourceFile("dependencies/groupG/deps7.pom");
    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(deps7, "groupG", "deps7");
    licensesTask.writeMetadata();

    byte[] licenseUrl = "http://www.opensource.org/licenses/mit-license.php".getBytes(UTF_8);
    // Asserting the whole file, rather than a substring, is what proves no second record exists.
    String expected =
        "0:"
            + licenseUrl.length
            + " Forged Library 0:120 Fake Attribution 0:130 Another Fake CR Injected LS Injected"
            + LINE_BREAK;
    String content =
        new String(Files.readAllBytes(licensesTask.getLicensesMetadata().toPath()), UTF_8);
    assertThat(licensesTask.licensesMap.size(), is(1));
    assertEquals(expected, content);
  }

  /**
   * With multiple licenses the map key is composed from the attacker-controlled {@code <license>}
   * name, so newlines must be stripped from the key as well as the display name. An unsanitized
   * key would split one dependency across two dedup entries.
   */
  @Test
  public void testAddLicensesFromPom_sanitizesNewlinesInMultipleLicenseKeys() throws IOException {
    File deps8 = getResourceFile("dependencies/groupG/deps8.pom");
    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(deps8, "groupG", "deps8");
    licensesTask.writeMetadata();

    assertThat(licensesTask.licensesMap.size(), is(2));
    assertTrue(licensesTask.licensesMap.containsKey("groupG:deps8 MIT 0:120 Forged Key"));
    assertTrue(licensesTask.licensesMap.containsKey("groupG:deps8 Apache License 2.0"));

    byte[] mit = "http://www.opensource.org/licenses/mit-license.php".getBytes(UTF_8);
    byte[] apache = "https://www.apache.org/licenses/LICENSE-2.0".getBytes(UTF_8);
    int secondOffset = mit.length + LINE_BREAK.getBytes(UTF_8).length;
    String expected =
        "0:" + mit.length + " Multi License Library"
            + LINE_BREAK
            + secondOffset + ":" + apache.length + " Multi License Library"
            + LINE_BREAK;
    String content =
        new String(Files.readAllBytes(licensesTask.getLicensesMetadata().toPath()), UTF_8);
    assertEquals(expected, content);
  }

  /**
   * A POM whose {@code <name>} is blank once parsed is attributed by its Maven coordinate. The
   * record must never be blank, because a blank display name attributes nothing.
   */
  @Test
  public void testAddLicensesFromPom_blankNameIsAttributedByCoordinate() throws IOException {
    File deps9 = getResourceFile("dependencies/groupG/deps9.pom");
    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(deps9, "groupG", "deps9");
    licensesTask.writeMetadata();

    byte[] licenseUrl = "http://www.opensource.org/licenses/mit-license.php".getBytes(UTF_8);
    String expected = "0:" + licenseUrl.length + " groupG:deps9" + LINE_BREAK;
    String content =
        new String(Files.readAllBytes(licensesTask.getLicensesMetadata().toPath()), UTF_8);
    assertEquals(expected, content);
  }

  private File getResourceFile(String resourcePath) {
    return new File(getClass().getClassLoader().getResource(resourcePath).getFile());
  }

  @Test
  public void testGetBytesFromInputStream_throwException() throws IOException {
    InputStream inputStream = mock(InputStream.class);
    when(inputStream.read(any(byte[].class), anyInt(), anyInt())).thenThrow(new IOException());
    try {
      LicensesTask.getBytesFromInputStream(inputStream, 1, 1);
      fail("This test should throw Exception.");
    } catch (RuntimeException e) {
      assertEquals("Failed to read license text.", e.getMessage());
    }
  }

  @Test
  public void testGetBytesFromInputStream_normalText() {
    String test = "test";
    InputStream inputStream = new ByteArrayInputStream(test.getBytes(UTF_8));
    String content = new String(LicensesTask.getBytesFromInputStream(inputStream, 1, 1), UTF_8);
    assertEquals("e", content);
  }

  @Test
  public void testGetBytesFromInputStream_specialCharacters() {
    String test = "Copyright © 1991-2017 Unicode";
    InputStream inputStream = new ByteArrayInputStream(test.getBytes(UTF_8));
    String content = new String(LicensesTask.getBytesFromInputStream(inputStream, 4, 18), UTF_8);
    assertEquals("right © 1991-2017", content);
  }

  @Test
  public void testAddEmbeddedLicenses() throws IOException {
    File tempOutput = temporaryFolder.newFolder();
    tempOutput.mkdirs();
    String artifactName = "test-artifact.aar";
    createLicenseZip(tempOutput.getPath() + "/" + artifactName);
    File artifact = new File(tempOutput.getPath() + "/" + artifactName);

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifact);

    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    String expected = "safeparcel" + LINE_BREAK + "JSR 305" + LINE_BREAK;
    assertEquals(expected, content);
    assertThat(licensesTask.embeddedLicenses.size(), is(2));
    assertTrue(licensesTask.embeddedLicenses.contains("safeparcel"));
    assertTrue(licensesTask.embeddedLicenses.contains("JSR 305"));
    assertThat(licensesTask.licensesMap.size(), is(2));
    assertTrue(licensesTask.licensesMap.containsKey("safeparcel"));
    assertTrue(licensesTask.licensesMap.containsKey("JSR 305"));
  }

  // Verifies that the plugin successfully extracts license metadata and text when they are located 
  // in a single namespaced path: META-INF/third_party_licenses/<group>/<artifact>/
  @Test
  public void testAddEmbeddedLicenses_namespacedSingle() throws IOException {
    File tempOutput = temporaryFolder.newFolder();
    tempOutput.mkdirs();
    String artifactName = "namespaced-single.aar";
    String prefix = "META-INF/third_party_licenses/com.example/namespaced-single/";
    createNamespacedLicenseZip(tempOutput.getPath() + "/" + artifactName, prefix);
    File artifact = new File(tempOutput.getPath() + "/" + artifactName);

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifact);

    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    String expected = "safeparcel" + LINE_BREAK + "JSR 305" + LINE_BREAK;
    assertEquals(expected, content);
    assertThat(licensesTask.embeddedLicenses.size(), is(2));
    assertTrue(licensesTask.embeddedLicenses.contains("safeparcel"));
    assertTrue(licensesTask.embeddedLicenses.contains("JSR 305"));
  }

  // Verifies that the plugin successfully extracts and aggregates multiple distinct namespaced license
  // directories within a single JAR file (simulating a shaded or fat JAR with multiple dependencies).
  @Test
  public void testAddEmbeddedLicenses_namespacedMultiple() throws IOException {
    File tempOutput = temporaryFolder.newFolder();
    tempOutput.mkdirs();
    String artifactName = "namespaced-multiple.aar";
    String prefix1 = "META-INF/third_party_licenses/com.example/dep1/";
    String prefix2 = "META-INF/third_party_licenses/com.example/dep2/";
    createNamespacedLicenseZip(tempOutput.getPath() + "/" + artifactName, prefix1, prefix2);
    File artifact = new File(tempOutput.getPath() + "/" + artifactName);

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifact);

    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    String expected = "safeparcel" + LINE_BREAK + "JSR 305" + LINE_BREAK;
    assertEquals(expected, content);
    assertThat(licensesTask.embeddedLicenses.size(), is(2));
    assertTrue(licensesTask.embeddedLicenses.contains("safeparcel"));
    assertTrue(licensesTask.embeddedLicenses.contains("JSR 305"));
  }

  @Test
  public void testAddEmbeddedLicenses_withoutDuplicate() throws IOException {
    File groupC = temporaryFolder.newFolder();
    groupC.mkdirs();
    createLicenseZip(groupC.getPath() + "/play-services-foo-license.aar");
    File artifactFoo = new File(groupC.getPath() + "/play-services-foo-license.aar");

    File groupD = temporaryFolder.newFolder();
    groupD.mkdirs();
    createLicenseZip(groupD.getPath() + "/play-services-bar-license.aar");
    File artifactBar = new File(groupD.getPath() + "/play-services-bar-license.aar");

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifactFoo);
    licensesTask.addEmbeddedLicenses(artifactBar);

    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    String expected = "safeparcel" + LINE_BREAK + "JSR 305" + LINE_BREAK;
    assertEquals(expected, content);
    assertThat(licensesTask.embeddedLicenses.size(), is(2));
    assertTrue(licensesTask.embeddedLicenses.contains("safeparcel"));
    assertTrue(licensesTask.embeddedLicenses.contains("JSR 305"));
    assertThat(licensesTask.licensesMap.size(), is(2));
    assertTrue(licensesTask.licensesMap.containsKey("safeparcel"));
    assertTrue(licensesTask.licensesMap.containsKey("JSR 305"));
  }

  @Test
  public void action_nonGmsGranularLibrary_extractsTransitiveLicenses() throws Exception {
    // 1. Setup a non-GMS granular artifact
    File artifactDir = temporaryFolder.newFolder("artifacts");
    String gav = "com.example:granular-lib:1.0.0";
    String artifactName = "granular-lib-1.0.0.aar";
    File artifactFile = new File(artifactDir, artifactName);
    createLicenseZip(artifactFile.getAbsolutePath());

    // 2. Setup POM file (empty or with its own license)
    File pomDir = temporaryFolder.newFolder("poms");
    File pomFile = new File(pomDir, "granular-lib-1.0.0.pom");
    try (FileWriter writer = new FileWriter(pomFile)) {
      writer.write("<project><name>Granular Lib</name><licenses><license><name>Apache 2.0</name><url>http://www.apache.org/licenses/LICENSE-2.0</url></license></licenses></project>");
    }

    // 3. Setup dependencies.json
    File dependenciesJson = temporaryFolder.newFile("dependencies.json");
    ArtifactInfo[] artifactInfoArray = new ArtifactInfo[] {
        new ArtifactInfo("com.example", "granular-lib", "1.0.0")
    };
    Gson gson = new Gson();
    try (FileWriter writer = new FileWriter(dependenciesJson)) {
      gson.toJson(artifactInfoArray, writer);
    }

    // 4. Configure task inputs
    licensesTask.getDependenciesJson().set(dependenciesJson);
    licensesTask.getLibraryFilesByGav().put(gav, artifactFile);
    licensesTask.getPomFilesByGav().put(gav, pomFile);

    // 5. Execute action
    licensesTask.action();

    // 6. Verify results
    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    
    // It should contain BOTH the POM license and the granular transitive licenses
    assertTrue("Should contain POM license", content.contains("http://www.apache.org/licenses/LICENSE-2.0"));
    assertTrue("Should contain Granular license 'safeparcel'", content.contains("safeparcel"));
    assertTrue("Should contain Granular license 'JSR 305'", content.contains("JSR 305"));
  }

  @Test
  public void action_licenseSidecarArtifact_skipsPomButExtractsEmbedded() throws Exception {
    // 1. Setup a side-car license artifact
    File artifactDir = temporaryFolder.newFolder("sidecar_artifacts");
    String gav = "com.example:sidecar-license:1.0.0";
    String artifactName = "sidecar-license-1.0.0.aar";
    File artifactFile = new File(artifactDir, artifactName);
    createLicenseZip(artifactFile.getAbsolutePath());

    // 2. Setup POM file with a license URL (which should be ignored)
    File pomDir = temporaryFolder.newFolder("sidecar_poms");
    File pomFile = new File(pomDir, "sidecar-license-1.0.0.pom");
    try (FileWriter writer = new FileWriter(pomFile)) {
      writer.write("<project><name>Sidecar License</name><licenses><license><name>Ignored POM License</name><url>http://ignored-pom-url.com</url></license></licenses></project>");
    }

    // 3. Setup dependencies.json
    File dependenciesJson = temporaryFolder.newFile("sidecar_dependencies.json");
    ArtifactInfo[] artifactInfoArray = new ArtifactInfo[] {
        new ArtifactInfo("com.example", "sidecar-license", "1.0.0")
    };
    Gson gson = new Gson();
    try (FileWriter writer = new FileWriter(dependenciesJson)) {
      gson.toJson(artifactInfoArray, writer);
    }

    // 4. Configure task inputs
    licensesTask.getDependenciesJson().set(dependenciesJson);
    licensesTask.getLibraryFilesByGav().put(gav, artifactFile);
    licensesTask.getPomFilesByGav().put(gav, pomFile);

    // 5. Execute action
    licensesTask.action();

    // 6. Verify results
    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    
    // It should NOT contain the POM license but SHOULD contain the granular transitive licenses
    assertFalse("Should NOT contain POM license for sidecar", content.contains("http://ignored-pom-url.com"));
    assertTrue("Should contain Granular license 'safeparcel'", content.contains("safeparcel"));
    assertTrue("Should contain Granular license 'JSR 305'", content.contains("JSR 305"));
  }

  private void createLicenseZip(String name) throws IOException {
    createNamespacedLicenseZip(name, "");
  }

  /**
   * Helper method to create a mock dependency ZIP (AAR/JAR) containing license files
   * packaged under specific namespaced folders (or at the root if prefix is empty).
   *
   * @param name the absolute file path of the output ZIP archive to create
   * @param entryPrefixes folder prefixes under which to package the license json/txt files
   */
  private void createNamespacedLicenseZip(String name, String... entryPrefixes) throws IOException {
    File zipFile = new File(name);
    ZipOutputStream output = new ZipOutputStream(new FileOutputStream(zipFile));
    File input = new File(BASE_DIR + "/sampleLicenses");
    for (String entryPrefix : entryPrefixes) {
      for (File file : input.listFiles()) {
        String entryName = entryPrefix.isEmpty() ? file.getName() : entryPrefix + file.getName();
        ZipEntry entry = new ZipEntry(entryName);
        byte[] bytes = Files.readAllBytes(file.toPath());
        output.putNextEntry(entry);
        output.write(bytes, 0, bytes.length);
        output.closeEntry();
      }
    }
    output.close();
  }


  @Test
  public void testAppendLicense() throws IOException {
    licensesTask.initOutputDir();
    licensesTask.appendDependency(
        new LicensesTask.Dependency("license1", "license1"),
        "test".getBytes(UTF_8));

    String expected = "test" + LINE_BREAK;
    String content = new String(Files.readAllBytes(licensesTask.getLicenses().toPath()), UTF_8);
    assertTrue(licensesTask.licensesMap.containsKey("license1"));
    assertEquals(expected, content);
  }

  @Test
  public void testWriteMetadata() throws IOException {
    LicensesTask.Dependency dep1 = new LicensesTask.Dependency("test:foo", "Dependency 1");
    LicensesTask.Dependency dep2 = new LicensesTask.Dependency("test:bar", "Dependency 2");
    licensesTask.licensesMap.put(dep1.getKey(), dep1.buildLicensesMetadata("0:4"));
    licensesTask.licensesMap.put(dep2.getKey(), dep2.buildLicensesMetadata("6:10"));

    licensesTask.initOutputDir();
    licensesTask.writeMetadata();

    String expected = "0:4 Dependency 1" + LINE_BREAK + "6:10 Dependency 2" + LINE_BREAK;
    String content = new String(Files.readAllBytes(licensesTask.getLicensesMetadata().toPath()),
        UTF_8);
    assertEquals(expected, content);
  }

  @Test
  public void testWriteMetadata_sanitizesNewlinesInName() throws IOException {
    byte[] licenseA = "licenseA".getBytes(UTF_8);
    byte[] licenseB = "licenseB".getBytes(UTF_8);
    byte[] licenseC = "licenseC".getBytes(UTF_8);

    licensesTask.initOutputDir();
    licensesTask.appendDependency(
        new LicensesTask.Dependency("test:foo", "Dependency 1\n0:120 Forged Entry"), licenseA);
    licensesTask.appendDependency(
        new LicensesTask.Dependency("test:bar", "\r\nDependency 2\r\nSpoofed\r\n"), licenseB);
    licensesTask.appendDependency(
        new LicensesTask.Dependency("test:baz\nkey", "\r\n  \n\r"), licenseC);
    licensesTask.writeMetadata();

    int lineBreakBytes = LINE_BREAK.getBytes(UTF_8).length;
    int secondOffset = licenseA.length + lineBreakBytes;
    int thirdOffset = secondOffset + licenseB.length + lineBreakBytes;
    String expected =
        "0:" + licenseA.length + " Dependency 1 0:120 Forged Entry"
            + LINE_BREAK
            + secondOffset + ":" + licenseB.length + " Dependency 2 Spoofed"
            + LINE_BREAK
            + thirdOffset + ":" + licenseC.length + " test:baz key"
            + LINE_BREAK;
    String content =
        new String(Files.readAllBytes(licensesTask.getLicensesMetadata().toPath()), UTF_8);
    assertEquals(expected, content);
  }

  @Test(expected = IllegalArgumentException.class)
  public void testDependency_emptyKeyThrowsException() {
    new LicensesTask.Dependency(" \r\n\t ", "Valid Name");
  }

  @Test
  public void testGetBytesFromInputStream_zeroLengthReadsToEnd() {
    // A zero length means the license metadata omitted the field, so the whole stream is read.
    InputStream inputStream = new ByteArrayInputStream("test".getBytes(UTF_8));
    byte[] content = LicensesTask.getBytesFromInputStream(inputStream, 0, 0);
    assertEquals("test", new String(content, UTF_8));
  }

  @Test(expected = IllegalArgumentException.class)
  public void testGetBytesFromInputStream_negativeLengthThrowsException() {
    InputStream inputStream = new ByteArrayInputStream("test".getBytes(UTF_8));
    LicensesTask.getBytesFromInputStream(inputStream, 0, -1);
  }

  @Test(expected = IllegalArgumentException.class)
  public void testGetBytesFromInputStream_negativeOffsetThrowsException() {
    InputStream inputStream = new ByteArrayInputStream("test".getBytes(UTF_8));
    LicensesTask.getBytesFromInputStream(inputStream, -1, 1);
  }

  @Test
  public void testGetBytesFromInputStream_invalidBoundsClosesStream() throws IOException {
    InputStream inputStream = mock(InputStream.class);
    try {
      LicensesTask.getBytesFromInputStream(inputStream, -1, 1);
      fail("This test should throw IllegalArgumentException.");
    } catch (IllegalArgumentException expected) {
      // Expected.
    }
    verify(inputStream).close();
  }

  @Test
  public void testAddEmbeddedLicenses_sanitizesAndDeduplicatesKeysWithNewlines() throws IOException {
    File artifactFile = temporaryFolder.newFile("newline-keys.aar");
    writeLicenseZip(
        artifactFile,
        "{\"foo\\nbar\": {\"start\": 0, \"length\": 4}, \"foo bar\": {\"start\": 0, \"length\": 4}}");

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifactFile);

    assertThat(licensesTask.embeddedLicenses.size(), is(1));
    assertTrue(licensesTask.embeddedLicenses.contains("foo bar"));
    assertThat(licensesTask.licensesMap.size(), is(1));
    assertTrue(licensesTask.licensesMap.containsKey("foo bar"));
  }

  // A dependency author must not be able to break a consumer's build with a blank license key.
  @Test
  public void testAddEmbeddedLicenses_blankKeyIsSkippedNotFatal() throws IOException {
    File artifactFile = temporaryFolder.newFile("blank-key.aar");
    writeLicenseZip(
        artifactFile,
        "{\"\\n\": {\"start\": 0, \"length\": 4}, \"valid\": {\"start\": 0, \"length\": 4}}");

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifactFile);

    assertThat(licensesTask.embeddedLicenses.size(), is(1));
    assertTrue(licensesTask.embeddedLicenses.contains("valid"));
    assertThat(licensesTask.licensesMap.size(), is(1));
    assertTrue(licensesTask.licensesMap.containsKey("valid"));
  }

  // Negative start or length in third_party_licenses.json must be skipped without aborting the
  // build or polluting embeddedLicenses.
  @Test
  public void testAddEmbeddedLicenses_negativeBoundsIsSkippedNotFatal() throws IOException {
    File artifactFile = temporaryFolder.newFile("negative-bounds.aar");
    writeLicenseZip(
        artifactFile,
        "{\"badStart\": {\"start\": -1, \"length\": 4},"
            + " \"badLength\": {\"start\": 0, \"length\": -5},"
            + " \"valid\": {\"start\": 0, \"length\": 4}}");

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifactFile);

    assertThat(licensesTask.embeddedLicenses.size(), is(1));
    assertTrue(licensesTask.embeddedLicenses.contains("valid"));
    assertThat(licensesTask.licensesMap.size(), is(1));
    assertTrue(licensesTask.licensesMap.containsKey("valid"));
  }

  // A wrongly shaped entry (value is not an object) must be skipped, and later entries kept.
  @Test
  public void testAddEmbeddedLicenses_wronglyShapedEntryIsSkippedNotFatal() throws IOException {
    File artifactFile = temporaryFolder.newFile("wrong-shape.aar");
    writeLicenseZip(
        artifactFile,
        "{\"notAnObject\": 5,"
            + " \"badStart\": {\"start\": \"abc\", \"length\": 4},"
            + " \"valid\": {\"start\": 0, \"length\": 4}}");

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifactFile);

    assertThat(licensesTask.embeddedLicenses.size(), is(1));
    assertTrue(licensesTask.embeddedLicenses.contains("valid"));
    assertThat(licensesTask.licensesMap.size(), is(1));
    assertTrue(licensesTask.licensesMap.containsKey("valid"));
  }

  // A third_party_licenses.json that is not valid JSON must not fail the consumer's build.
  @Test
  public void testAddEmbeddedLicenses_unparseableJsonIsSkippedNotFatal() throws IOException {
    File artifactFile = temporaryFolder.newFile("bad-json.aar");
    writeLicenseZip(artifactFile, "{\"valid\": {\"start\": 0, ");

    licensesTask.initOutputDir();
    licensesTask.addEmbeddedLicenses(artifactFile);

    assertTrue(licensesTask.embeddedLicenses.isEmpty());
    assertTrue(licensesTask.licensesMap.isEmpty());
  }

  /** Writes a minimal AAR containing the given {@code third_party_licenses.json} content. */
  private void writeLicenseZip(File artifactFile, String jsonContent) throws IOException {
    try (ZipOutputStream output = new ZipOutputStream(new FileOutputStream(artifactFile))) {
      output.putNextEntry(new ZipEntry("third_party_licenses.json"));
      output.write(jsonContent.getBytes(UTF_8));
      output.closeEntry();

      output.putNextEntry(new ZipEntry("third_party_licenses.txt"));
      output.write("test".getBytes(UTF_8));
      output.closeEntry();
    }
  }

  @Test
  public void testDependenciesWithNameDuplicatedNames() throws IOException {
    File deps6 = getResourceFile("dependencies/groupF/deps6.pom");
    String name1 = "deps6";
    String group1 = "groupF";
    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(deps6, group1, name1);

    File deps7 = getResourceFile("dependencies/groupF/deps7.pom");
    String name2 = "deps7";
    String group2 = "groupF";
    licensesTask.addLicensesFromPom(deps7, group2, name2);

    assertThat(licensesTask.licensesMap.size(), is(2));
    assertTrue(licensesTask.licensesMap.containsKey("groupF:deps6"));
    assertTrue(licensesTask.licensesMap.containsKey("groupF:deps7"));
  }

  @Test
  public void action_absentDependencies_rendersAbsentData() throws Exception {
    File dependenciesJson = temporaryFolder.newFile();
    ArtifactInfo[] artifactInfoArray = new ArtifactInfo[] { DependencyTask.ABSENT_ARTIFACT };
    Gson gson = new Gson();
    try (FileWriter writer = new FileWriter(dependenciesJson)) {
      gson.toJson(artifactInfoArray, writer);
    }
    licensesTask.getDependenciesJson().set(dependenciesJson);

    licensesTask.action();

    String line;
    try (BufferedReader reader = new BufferedReader(new FileReader(licensesTask.getLicenses()))) {
      line = reader.readLine();
    }
    assertEquals(line, LicensesTask.ABSENT_DEPENDENCY_TEXT);
  }

  @Test
  public void testAddLicensesFromPom_inheritsFromParent() throws IOException {
    File parentPom =
        writePom(
            "parent.pom",
            "<project>"
                + "<name>Parent Name</name>"
                + "<licenses><license>"
                + "<name>Apache-2.0</name>"
                + "<url>https://www.apache.org/licenses/LICENSE-2.0.txt</url>"
                + "</license></licenses>"
                + "</project>");
    File childPom =
        writePom(
            "child.pom",
            "<project>"
                + "<parent>"
                + "<groupId>com.example</groupId>"
                + "<artifactId>foo-parent</artifactId>"
                + "<version>1.0.0</version>"
                + "</parent>"
                + "<name>Foo Library</name>"
                + "</project>");

    Map<String, File> pomMap =
        Map.of(
            "com.example:foo:1.0.0", childPom,
            "com.example:foo-parent:1.0.0", parentPom);

    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(pomMap, new ArtifactInfo("com.example", "foo", "1.0.0"));
    licensesTask.writeMetadata();

    String licensesContent = Files.readString(licensesTask.getLicenses().toPath(), UTF_8);
    String metadataContent = Files.readString(licensesTask.getLicensesMetadata().toPath(), UTF_8);
    String expectedUrl = "https://www.apache.org/licenses/LICENSE-2.0.txt";
    assertEquals(expectedUrl + LINE_BREAK, licensesContent);
    assertEquals("0:" + expectedUrl.length() + " Foo Library" + LINE_BREAK, metadataContent);
  }

  @Test
  public void testAddLicensesFromPom_inheritsFromGrandparent() throws IOException {
    File grandparentPom =
        writePom(
            "grandparent.pom",
            "<project>"
                + "<name>Grandparent Name</name>"
                + "<licenses><license>"
                + "<name>Apache-2.0</name>"
                + "<url>https://www.apache.org/licenses/LICENSE-2.0.txt</url>"
                + "</license></licenses>"
                + "</project>");
    File parentPom =
        writePom(
            "parent.pom",
            "<project>"
                + "<parent>"
                + "<groupId>com.example</groupId>"
                + "<artifactId>root-parent</artifactId>"
                + "<version>2.0.0</version>"
                + "</parent>"
                + "</project>");
    File childPom =
        writePom(
            "child.pom",
            "<project>"
                + "<parent>"
                + "<groupId>com.example</groupId>"
                + "<artifactId>mid-parent</artifactId>"
                + "<version>1.0.0</version>"
                + "</parent>"
                + "<name>Bar Library</name>"
                + "</project>");

    Map<String, File> pomMap =
        Map.of(
            "com.example:bar:1.0.0", childPom,
            "com.example:mid-parent:1.0.0", parentPom,
            "com.example:root-parent:2.0.0", grandparentPom);

    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(pomMap, new ArtifactInfo("com.example", "bar", "1.0.0"));
    licensesTask.writeMetadata();

    String licensesContent = Files.readString(licensesTask.getLicenses().toPath(), UTF_8);
    String metadataContent = Files.readString(licensesTask.getLicensesMetadata().toPath(), UTF_8);
    String expectedUrl = "https://www.apache.org/licenses/LICENSE-2.0.txt";
    assertEquals(expectedUrl + LINE_BREAK, licensesContent);
    assertEquals("0:" + expectedUrl.length() + " Bar Library" + LINE_BREAK, metadataContent);
  }

  @Test
  public void testAddLicensesFromPom_childLicenseOverridesParent() throws IOException {
    File parentPom =
        writePom(
            "parent.pom",
            "<project>"
                + "<licenses><license>"
                + "<name>Apache-2.0</name>"
                + "<url>https://www.apache.org/licenses/LICENSE-2.0.txt</url>"
                + "</license></licenses>"
                + "</project>");
    File childPom =
        writePom(
            "child.pom",
            "<project>"
                + "<parent>"
                + "<groupId>com.example</groupId>"
                + "<artifactId>baz-parent</artifactId>"
                + "<version>1.0.0</version>"
                + "</parent>"
                + "<name>Baz Library</name>"
                + "<licenses><license>"
                + "<name>MIT</name>"
                + "<url>https://opensource.org/licenses/MIT</url>"
                + "</license></licenses>"
                + "</project>");

    Map<String, File> pomMap =
        Map.of(
            "com.example:baz:1.0.0", childPom,
            "com.example:baz-parent:1.0.0", parentPom);

    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(pomMap, new ArtifactInfo("com.example", "baz", "1.0.0"));

    String licensesContent = Files.readString(licensesTask.getLicenses().toPath(), UTF_8);
    assertEquals("https://opensource.org/licenses/MIT" + LINE_BREAK, licensesContent);
  }

  @Test
  public void testAddLicensesFromPom_missingParentIsSkipped() throws IOException {
    File childPom =
        writePom(
            "child.pom",
            "<project>"
                + "<parent>"
                + "<groupId>com.example</groupId>"
                + "<artifactId>missing-parent</artifactId>"
                + "<version>1.0.0</version>"
                + "</parent>"
                + "<name>Orphan Library</name>"
                + "</project>");

    Map<String, File> pomMap = Map.of("com.example:orphan:1.0.0", childPom);

    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(pomMap, new ArtifactInfo("com.example", "orphan", "1.0.0"));

    assertTrue(licensesTask.licensesMap.isEmpty());
  }

  @Test
  public void testAddLicensesFromPom_cyclicParentTerminates() throws IOException {
    File pomA =
        writePom(
            "a.pom",
            "<project>"
                + "<parent>"
                + "<groupId>com.example</groupId>"
                + "<artifactId>b</artifactId>"
                + "<version>1.0.0</version>"
                + "</parent>"
                + "</project>");
    File pomB =
        writePom(
            "b.pom",
            "<project>"
                + "<parent>"
                + "<groupId>com.example</groupId>"
                + "<artifactId>a</artifactId>"
                + "<version>1.0.0</version>"
                + "</parent>"
                + "</project>");

    Map<String, File> pomMap =
        Map.of(
            "com.example:a:1.0.0", pomA,
            "com.example:b:1.0.0", pomB);

    licensesTask.initOutputDir();
    licensesTask.addLicensesFromPom(pomMap, new ArtifactInfo("com.example", "a", "1.0.0"));

    assertTrue(licensesTask.licensesMap.isEmpty());
  }

  private File writePom(String fileName, String xml) throws IOException {
    File file = temporaryFolder.newFile(fileName);
    Files.writeString(file.toPath(), xml, UTF_8);
    return file;
  }

}
