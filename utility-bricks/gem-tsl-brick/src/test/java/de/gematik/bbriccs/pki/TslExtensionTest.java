/*
 * Copyright (Change Date see Readme) gematik GmbH
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * *******
 *
 * For additional notes and disclaimer from gematik and in case of changes by gematik find details in the "Readme" file.
 */

package de.gematik.bbriccs.pki;

import static org.junit.jupiter.api.Assertions.*;

import de.gematik.bbriccs.oid.CertificateTypeOid;
import de.gematik.bbriccs.utils.ResourceLoader;
import de.gematik.pki.gemlibpki.commons.tsl.TslConstants;
import de.gematik.pki.gemlibpki.commons.tsl.TslConverter;
import de.gematik.pki.gemlibpki.commons.tsl.TslInformationProvider;
import eu.europa.esig.trustedlist.jaxb.tsl.ExtensionType;
import eu.europa.esig.trustedlist.jaxb.tsl.ExtensionsListType;
import eu.europa.esig.trustedlist.jaxb.tsl.TSPServiceInformationType;
import javax.xml.parsers.DocumentBuilderFactory;
import lombok.SneakyThrows;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

class TslExtensionTest {

  private static final String TSL_NS = "http://uri.etsi.org/02231/v2#";
  private static final String TSL_PATH = "examples/ECC_RSA_TSLCerts.txt";

  @SneakyThrows
  private static Document newDocument() {
    val dbf = DocumentBuilderFactory.newInstance();
    dbf.setNamespaceAware(true);
    return dbf.newDocumentBuilder().newDocument();
  }

  private static Element element(Document doc, String localName, String text) {
    val el = doc.createElementNS(TSL_NS, "ns:" + localName);
    el.setTextContent(text);
    return el;
  }

  private static ExtensionType extension(Object... content) {
    val ext = new ExtensionType();
    ext.setCritical(false);
    for (val c : content) {
      ext.getContent().add(c);
    }
    return ext;
  }

  private static TSPServiceInformationType serviceInformationWith(ExtensionType... extensions) {
    val si = new TSPServiceInformationType();
    val list = new ExtensionsListType();
    for (val e : extensions) {
      list.getExtension().add(e);
    }
    si.setServiceInformationExtensions(list);
    return si;
  }

  @Test
  void shouldCreateFromDomElements() {
    val doc = newDocument();
    val oid = element(doc, "ExtensionOID", "1.2.276.0.76.4.202");
    val value = element(doc, "ExtensionValue", "oid_fd_enc");

    val ext = TslExtension.from(oid, value);

    assertEquals("1.2.276.0.76.4.202", ext.numericOid());
    assertEquals("oid_fd_enc", ext.nodeName());
    assertDoesNotThrow(ext::hashCode);
  }

  @Test
  void shouldBeEqualByValue() {
    val a = TslExtension.from("1.2.276.0.76.4.203", "oid_fd_sig");
    val b = TslExtension.from(CertificateTypeOid.OID_FD_SIG);
    assertEquals(a, b);
    assertNotEquals(a, TslExtension.from("1.2.276.0.76.4.202", "oid_fd_sig"));
  }

  @Test
  void shouldWrapAnyOidImplementation() {
    val ext = new TslExtension(CertificateTypeOid.OID_FD_SIG);
    assertSame(CertificateTypeOid.OID_FD_SIG, ext.oid());
    assertEquals(CertificateTypeOid.OID_FD_SIG.getValue(), ext.numericOid());
    assertEquals(CertificateTypeOid.OID_FD_SIG.getDisplay(), ext.nodeName());
  }

  @Test
  void shouldMatchByNumericOidAcrossOidImplementations() {
    val parsed = TslExtension.from("1.2.276.0.76.4.203", "oid_fd_sig");
    val typed = new TslExtension(CertificateTypeOid.OID_FD_SIG);
    assertTrue(parsed.matches(typed));
    assertTrue(typed.matches(parsed));

    assertEquals(typed, parsed);
    assertEquals(parsed, typed);

    assertFalse(parsed.matches(new TslExtension(CertificateTypeOid.OID_FD_ENC)));
    assertFalse(parsed.matches(null));

    // NOSONAR on purpose, these are for covering the equals method entirely
    assertEquals(parsed, parsed); // NOSONAR
    assertNotEquals(parsed, null); // NOSONAR
    assertNotEquals(parsed, "hello world"); // NOSONAR
  }

  @Test
  void shouldMapExtensionsFromServiceInformation() {
    val doc = newDocument();
    val si =
        serviceInformationWith(
            extension(
                element(doc, "ExtensionOID", "1.2.276.0.76.4.202"),
                element(doc, "ExtensionValue", "oid_fd_enc")),
            extension(
                element(doc, "ExtensionOID", "1.2.276.0.76.4.203"),
                element(doc, "ExtensionValue", "oid_fd_sig")));

    val extensions = TslExtension.toExtensions(si);

    assertEquals(2, extensions.size());
    assertTrue(extensions.contains(TslExtension.from("1.2.276.0.76.4.202", "oid_fd_enc")));
    assertTrue(extensions.contains(TslExtension.from("1.2.276.0.76.4.203", "oid_fd_sig")));
  }

  @Test
  void shouldIgnoreExtensionsWithNonElementContent() {
    val doc = newDocument();
    val si =
        serviceInformationWith(
            extension("some text", element(doc, "ExtensionValue", "oid_fd_enc")),
            extension(element(doc, "ExtensionOID", "1.2.276.0.76.4.203"), "some text"),
            extension(
                element(doc, "ExtensionOID", "1.2.276.0.76.4.69"),
                element(doc, "ExtensionValue", "oid_egk_encv")));

    val extensions = TslExtension.toExtensions(si);

    assertEquals(1, extensions.size());
    assertEquals(TslExtension.from("1.2.276.0.76.4.69", "oid_egk_encv"), extensions.get(0));
  }

  @Test
  void shouldReturnEmptyListWhenNoExtensionsPresent() {
    val si = serviceInformationWith();
    assertTrue(TslExtension.toExtensions(si).isEmpty());
  }

  @Test
  void shouldMapExtensionsFromRealTsl() {
    val tslContent = ResourceLoader.readFileFromResource(TSL_PATH).getBytes();
    val tsl = TslConverter.bytesToTslUnsigned(tslContent);
    val services = new TslInformationProvider(tsl).getTspServices();

    val allExtensions =
        services.stream()
            .map(s -> s.getTspServiceType().getServiceInformation())
            .map(TslExtension::toExtensions)
            .flatMap(java.util.List::stream)
            .toList();

    // 654 ServiceInformationExtensions in the fixture, every one has an OID/value pair
    assertEquals(654, allExtensions.size());
    assertTrue(allExtensions.stream().allMatch(e -> e.numericOid().startsWith("1.2.276.0.76.4.")));
    assertTrue(allExtensions.stream().noneMatch(e -> e.nodeName().isBlank()));

    val fdEnc = TslExtension.from("1.2.276.0.76.4.202", "oid_fd_enc");
    val fdSig = TslExtension.from("1.2.276.0.76.4.203", "oid_fd_sig");
    assertEquals(12, allExtensions.stream().filter(fdEnc::equals).count());
    assertEquals(12, allExtensions.stream().filter(fdSig::equals).count());

    // every service carrying FD_ENC/FD_SIG is a CA/PKC service
    val fdServices =
        services.stream()
            .filter(
                s -> {
                  val ext =
                      TslExtension.toExtensions(s.getTspServiceType().getServiceInformation());
                  return ext.contains(fdEnc) || ext.contains(fdSig);
                })
            .toList();
    assertEquals(12, fdServices.size());
    assertTrue(fdServices.stream().allMatch(s -> s.hasServiceTypeIdentifier(TslConstants.STI_PKC)));
  }
}
