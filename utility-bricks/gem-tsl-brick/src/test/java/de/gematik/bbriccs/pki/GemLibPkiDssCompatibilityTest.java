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

import de.gematik.bbriccs.utils.ResourceLoader;
import de.gematik.pki.gemlibpki.commons.tsl.TslConstants;
import de.gematik.pki.gemlibpki.commons.tsl.TslConverter;
import de.gematik.pki.gemlibpki.commons.tsl.TslInformationProvider;
import de.gematik.pki.gemlibpki.commons.tsl.TslReader;
import de.gematik.pki.gemlibpki.commons.tsl.TspService;
import eu.europa.esig.dss.model.x509.CertificateToken;
import eu.europa.esig.dss.spi.DSSUtils;
import eu.europa.esig.trustedlist.jaxb.tsl.DigitalIdentityType;
import eu.europa.esig.trustedlist.jaxb.tsl.TrustStatusListType;
import java.math.BigInteger;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.val;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Smoke tests ensuring that the version of gemLibPki and the DSS libraries (dss-bom) on the
 * classpath work together: gemLibPki parses TSLs into DSS' JAXB model and the resulting
 * certificates must be consumable by both the JCA and DSS' own certificate model.
 */
class GemLibPkiDssCompatibilityTest {

  private static final String TSL_PATH = "examples/ECC_RSA_TSLCerts.txt";

  private static byte[] tslBytes;
  private static TrustStatusListType tsl;
  private static List<TspService> tspServices;

  @BeforeAll
  static void setup() {
    tslBytes = ResourceLoader.readFileFromResource(TSL_PATH).getBytes();
    tsl = TslConverter.bytesToTslUnsigned(tslBytes);
    tspServices = new TslInformationProvider(tsl).getTspServices();
  }

  private static Stream<DigitalIdentityType> allDigitalIds() {
    return tspServices.stream()
        .map(s -> s.getTspServiceType().getServiceInformation().getServiceDigitalIdentity())
        .filter(Objects::nonNull)
        .flatMap(sdi -> sdi.getDigitalId().stream())
        .filter(d -> d.getX509Certificate() != null);
  }

  @Test
  void shouldParseTslIntoDssJaxbModel() {
    assertNotNull(tsl);
    assertEquals(BigInteger.valueOf(10511), TslReader.getTslSeqNr(tsl));
    assertEquals(
        "TEST-ONLY gematik GmbH",
        tsl.getSchemeInformation().getSchemeOperatorName().getName().get(0).getValue());
    assertEquals(12, tsl.getTrustServiceProviderList().getTrustServiceProvider().size());
    assertNotNull(TslReader.getIssueDate(tsl));
    assertNotNull(TslReader.getNextUpdate(tsl));
  }

  @Test
  void shouldProvideAllTspServices() {
    assertEquals(266, tspServices.size());
    val pkc = new TslInformationProvider(tsl).getFilteredTspServices(List.of(TslConstants.STI_PKC));
    assertEquals(130, pkc.size());
    assertTrue(pkc.stream().allMatch(s -> s.hasServiceTypeIdentifier(TslConstants.STI_PKC)));
    assertEquals(95, tspServices.stream().filter(TspService::isOcspService).count());
  }

  @Test
  void shouldRoundTripTslThroughGemLibPkiConverter() {
    val bytes = TslConverter.tslUnsignedToBytes(tsl);
    val reparsed = TslConverter.bytesToTslUnsigned(bytes);
    assertEquals(TslReader.getTslSeqNr(tsl), TslReader.getTslSeqNr(reparsed));
    assertEquals(266, new TslInformationProvider(reparsed).getTspServices().size());

    val doc = TslConverter.bytesToDoc(tslBytes);
    assertEquals("TrustServiceStatusList", doc.getDocumentElement().getLocalName());
    val docBytes = TslConverter.docToBytes(doc);
    assertEquals(
        TslReader.getTslSeqNr(tsl),
        TslReader.getTslSeqNr(TslConverter.bytesToTslUnsigned(docBytes)));
  }

  @Test
  void shouldExposeTslSignerCertificate() {
    val signer =
        assertDoesNotThrow(
            () -> de.gematik.pki.gemlibpki.commons.tsl.TslUtils.getFirstTslSignerCertificate(tsl));
    assertNotNull(signer);
    assertNotNull(signer.getSubjectX500Principal());
  }

  @Test
  void shouldLoadEveryTslCertificateWithJcaAndDss() {
    val digitalIds = allDigitalIds().toList();
    assertEquals(250, digitalIds.size());

    for (val digitalId : digitalIds) {
      val raw = digitalId.getX509Certificate();
      CertificateToken token = assertDoesNotThrow(() -> DSSUtils.loadCertificate(raw));
      assertNotNull(token.getDSSIdAsString());
      assertNotNull(token.getPublicKey());
      assertArrayEquals(raw, token.getEncoded());
    }
  }

  @Test
  void shouldReturnFirstCertificateForEveryServiceViaGemLibPki() {
    val withCerts =
        tspServices.stream()
            .filter(
                s ->
                    s
                        .getTspServiceType()
                        .getServiceInformation()
                        .getServiceDigitalIdentity()
                        .getDigitalId()
                        .stream()
                        .anyMatch(d -> d.getX509Certificate() != null))
            .toList();
    assertFalse(withCerts.isEmpty());
    for (val service : withCerts) {
      val cert = assertDoesNotThrow(service::getFirstX509Certificate);
      assertNotNull(cert);
      assertTrue(service.containsCertificate(cert));
      assertTrue(service.getMatchingCertificate(cert).isPresent());
    }
  }

  @Test
  void shouldAgreeOnCaFlagBetweenDssAndJcaForFilteredCerts() {
    val wrapper = new TslListWrapper(tsl);
    val certs = wrapper.getFilteredForFDSicAndEncX509Certificates();
    assertEquals(12, certs.size());
    for (val cert : certs) {
      val token = new CertificateToken(cert);
      assertTrue(token.isCA());
      assertEquals(cert.getBasicConstraints() >= 0, token.isCA());
      assertNotNull(token.getSignatureAlgorithm());
      assertEquals(cert.getPublicKey(), token.getPublicKey());
    }
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "examples/ECC_RSA_TSLCerts.txt",
        "examples/ECC_RSA_TSLCertsWithoutExtensionsEndsWith202.txt",
        "examples/ECC_RSA_TSLCerts_Without_ExtensionEndsWith202Or203.txt"
      })
  void shouldParseAllFixtures(String path) {
    val parsed =
        TslConverter.bytesToTslUnsigned(ResourceLoader.readFileFromResource(path).getBytes());
    assertEquals(266, new TslInformationProvider(parsed).getTspServices().size());
    assertDoesNotThrow(
        () -> new TslListWrapper(parsed).getFilteredForFDSicAndEncX509Certificates());
  }
}
