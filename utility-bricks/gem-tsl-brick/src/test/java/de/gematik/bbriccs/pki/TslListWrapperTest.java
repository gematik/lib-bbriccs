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
import static org.mockito.Mockito.mockStatic;

import de.gematik.bbriccs.oid.CertificateTypeOid;
import de.gematik.bbriccs.utils.ResourceLoader;
import de.gematik.pki.gemlibpki.commons.tsl.TslConverter;
import eu.europa.esig.trustedlist.jaxb.tsl.TrustStatusListType;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Set;
import lombok.val;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TslListWrapperTest {

  private static final String TSL_PATH = "examples/ECC_RSA_TSLCerts.txt";
  private static final String TSL_WITHOUT_202_PATH =
      "examples/ECC_RSA_TSLCertsWithoutExtensionsEndsWith202.txt";
  private static final String TSL_WITHOUT_202_AND_203_PATH =
      "examples/ECC_RSA_TSLCerts_Without_ExtensionEndsWith202Or203.txt";

  private static final TslExtension FD_ENC = TslExtension.from("1.2.276.0.76.4.202", "oid_fd_enc");
  private static final TslExtension FD_SIG = TslExtension.from("1.2.276.0.76.4.203", "oid_fd_sig");

  private static TslListWrapper fullWrapper;

  static TslListWrapper load(String path) {
    val body = ResourceLoader.readFileFromResource(path);
    return new TslListWrapper(TslConverter.bytesToTslUnsigned(body.getBytes()));
  }

  @BeforeAll
  static void setup() {
    fullWrapper = load(TSL_PATH);
  }

  @Test
  void shouldInstantiateFromParsedTsl() {
    assertNotNull(fullWrapper);
    assertNotNull(fullWrapper.getProvider());
    assertEquals(266, fullWrapper.getProvider().getTspServices().size());
  }

  @Test
  void shouldInstantiateFromEmptyTsl() {
    // TSLAbility in the testsuite constructs the wrapper this way on empty HTTP bodies
    assertDoesNotThrow(() -> new TslListWrapper(new TrustStatusListType()));
  }

  @Test
  void shouldFilterFdSigAndEncCertificates() {
    val certs = fullWrapper.getFilteredForFDSicAndEncX509Certificates();
    assertEquals(12, certs.size());
    assertTrue(certs.stream().allMatch(c -> c.getBasicConstraints() >= 0), "all must be CA certs");
  }

  @Test
  void shouldContainBothEccAndRsaCertificates() {
    val algorithms =
        fullWrapper.getFilteredForFDSicAndEncX509Certificates().stream()
            .map(c -> c.getPublicKey().getAlgorithm())
            .collect(java.util.stream.Collectors.toSet());
    assertEquals(Set.of("EC", "RSA"), algorithms);
  }

  @Test
  void shouldReturnSameResultForExplicitDefaultExtensions() {
    val defaults = fullWrapper.getFilteredForFDSicAndEncX509Certificates();
    val explicit = fullWrapper.getFilteredCaList(FD_ENC, FD_SIG);
    assertEquals(defaults, explicit);
  }

  @Test
  void shouldMatchOnEitherExtension() {
    val onlyEnc = fullWrapper.getFilteredCaList(FD_ENC, TslExtension.from("0.0", "none"));
    val onlySig = fullWrapper.getFilteredCaList(TslExtension.from("0.0", "none"), FD_SIG);
    assertEquals(12, onlyEnc.size());
    assertEquals(12, onlySig.size());
    // in the fixture every FD-CA carries both extensions
    assertEquals(onlyEnc, onlySig);
  }

  @Test
  void shouldSneakilyThrowWhenCertificateFactoryIsBroken() {
    val freshlyWrapped = load(TSL_PATH);
    try (val certFactory = mockStatic(CertificateFactory.class)) {
      certFactory
          .when(() -> CertificateFactory.getInstance("X.509"))
          .thenThrow(new CertificateException("mocked"));
      assertThrows(
          CertificateException.class, freshlyWrapped::getFilteredForFDSicAndEncX509Certificates);
    }
  }

  @Test
  void shouldMatchOnNumericOidOnly() {
    // the node name / display must not influence matching
    val otherName = TslExtension.from("1.2.276.0.76.4.202", "whatever");
    val unknown = TslExtension.from("1.2.276.0.76.4.999", "oid_fd_sig");
    assertEquals(12, fullWrapper.getFilteredCaList(otherName, unknown).size());
    assertTrue(fullWrapper.getFilteredCaList(unknown, unknown).isEmpty());
  }

  @Test
  void shouldAcceptCertificateTypeOidBasedExtensions() {
    val enc = new TslExtension(CertificateTypeOid.OID_FD_ENC);
    val sig = new TslExtension(CertificateTypeOid.OID_FD_SIG);
    assertEquals(
        fullWrapper.getFilteredForFDSicAndEncX509Certificates(),
        fullWrapper.getFilteredCaList(enc, sig));
    assertTrue(
        fullWrapper
            .getFilteredCaList(
                new TslExtension(CertificateTypeOid.OID_HBA_QES),
                new TslExtension(CertificateTypeOid.OID_HBA_QES))
            .isEmpty());
  }

  @Test
  void shouldOnlyConsiderCaPkcServices() {
    // 1.2.276.0.76.4.69 (oid_egk_encv) is carried by CA/PKC and by non-CA services
    val egkEnc = TslExtension.from("1.2.276.0.76.4.69", "oid_egk_encv");
    val certs = fullWrapper.getFilteredCaList(egkEnc, egkEnc);
    assertFalse(certs.isEmpty());
    assertTrue(certs.stream().allMatch(c -> c.getBasicConstraints() >= 0));
  }

  @Test
  void shouldStillFindCertificatesViaSigExtensionWhenEncExtensionIsMissing() {
    val wrapper = load(TSL_WITHOUT_202_PATH);
    assertTrue(wrapper.getFilteredCaList(FD_ENC, TslExtension.from("0.0", "none")).isEmpty());
    val certs = wrapper.getFilteredForFDSicAndEncX509Certificates();
    assertEquals(12, certs.size());
    assertEquals(fullWrapper.getFilteredForFDSicAndEncX509Certificates(), certs);
  }

  @Test
  void shouldReturnEmptySetWhenNeitherExtensionIsPresent() {
    val wrapper = load(TSL_WITHOUT_202_AND_203_PATH);
    assertTrue(wrapper.getFilteredForFDSicAndEncX509Certificates().isEmpty());
  }

  @Test
  void shouldProduceValidX509Certificates() {
    Set<X509Certificate> certs = fullWrapper.getFilteredForFDSicAndEncX509Certificates();
    for (val cert : certs) {
      assertEquals("X.509", cert.getType());
      assertNotNull(cert.getSubjectX500Principal());
      assertNotNull(cert.getIssuerX500Principal());
      assertNotNull(cert.getSerialNumber());
      assertDoesNotThrow(cert::getEncoded);
      // all FD CAs in the fixture are Komponenten-CAs issued by a gematik root CA
      assertTrue(cert.getSubjectX500Principal().getName().contains("KOMP-CA"));
      assertTrue(cert.getIssuerX500Principal().getName().contains("CN=GEM.RCA"));
    }
  }

  @Test
  void shouldProvideCompactToString() {
    val str = assertDoesNotThrow(fullWrapper::toString);
    assertTrue(str.startsWith("TSL["));
    assertTrue(str.contains("services=266"));
    assertFalse(str.contains("n/a"));
  }

  @Test
  void shouldProvideCompactToStringForEmptyList() {
    val empty = assertDoesNotThrow(() -> new TslListWrapper(new TrustStatusListType()).toString());
    assertTrue(empty.contains("seq=n/a"));
    assertTrue(empty.contains("services=0"));
  }
}
