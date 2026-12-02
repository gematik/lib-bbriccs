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

import de.gematik.bbriccs.crypto.BC;
import de.gematik.bbriccs.crypto.CryptoSystem;
import de.gematik.bbriccs.crypto.certificate.X509CertificateWrapper;
import de.gematik.bbriccs.oid.CertificateTypeOid;
import de.gematik.bbriccs.utils.ResourceLoader;
import de.gematik.pki.gemlibpki.commons.certificate.Policies;
import de.gematik.pki.gemlibpki.commons.ocsp.OcspRequestGenerator;
import de.gematik.pki.gemlibpki.commons.ocsp.OcspResponseGenerator;
import de.gematik.pki.gemlibpki.commons.ocsp.OcspUtils;
import de.gematik.pki.gemlibpki.commons.tsl.TslConverter;
import de.gematik.pki.gemlibpki.commons.utils.CertReader;
import de.gematik.pki.gemlibpki.commons.utils.GemLibPkiUtils;
import de.gematik.pki.gemlibpki.commons.utils.P12Container;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Set;
import lombok.SneakyThrows;
import lombok.val;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.CertificatePolicies;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.PolicyInformation;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cert.ocsp.CertificateStatus;
import org.bouncycastle.cert.ocsp.OCSPReq;
import org.bouncycastle.cert.ocsp.OCSPResp;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaContentVerifierProviderBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Smoke tests ensuring that gemLibPki and the BouncyCastle version provided through crypto-brick
 * work together: gemLibPki returns BC types (OCSPReq, OCSPResp, Extension, ...) and relies on the
 * BC security provider, which crypto-brick installs via {@link BC#init()}. Any BC version drift
 * between the two must surface here.
 */
class GemLibPkiBouncyCastleCompatibilityTest {

  private static final String TSL_PATH = "examples/ECC_RSA_TSLCerts.txt";

  private static Set<X509Certificate> tslCaCerts;

  @BeforeAll
  static void setup() {
    BC.init();
    GemLibPkiUtils.setBouncyCastleProvider();
    val tsl =
        TslConverter.bytesToTslUnsigned(ResourceLoader.readFileFromResource(TSL_PATH).getBytes());
    tslCaCerts = new TslListWrapper(tsl).getFilteredForFDSicAndEncX509Certificates();
  }

  @SneakyThrows
  private static KeyPair generateKeyPair(CryptoSystem cryptoSystem) {
    return switch (cryptoSystem) {
      case ECC_256 -> {
        val kpg = KeyPairGenerator.getInstance("EC", BC.getSecurityProvider());
        kpg.initialize(new ECGenParameterSpec("brainpoolP256r1"));
        yield kpg.generateKeyPair();
      }
      case RSA_2048, RSA_PSS_2048 -> {
        val kpg = KeyPairGenerator.getInstance("RSA", BC.getSecurityProvider());
        kpg.initialize(2048);
        yield kpg.generateKeyPair();
      }
    };
  }

  private static String signatureAlgorithm(CryptoSystem cryptoSystem) {
    return cryptoSystem == CryptoSystem.ECC_256 ? "SHA256withECDSA" : "SHA256withRSA";
  }

  @SneakyThrows
  private static X509Certificate buildCertificate(
      CryptoSystem cryptoSystem,
      String subject,
      KeyPair subjectKeys,
      X500Name issuer,
      KeyPair issuerKeys,
      boolean isCa,
      CertificateTypeOid policy) {
    val now = Instant.now();
    val builder =
        new JcaX509v3CertificateBuilder(
            issuer,
            BigInteger.valueOf(System.nanoTime()),
            Date.from(now.minus(1, ChronoUnit.HOURS)),
            Date.from(now.plus(1, ChronoUnit.DAYS)),
            new X500Name(subject),
            subjectKeys.getPublic());
    builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(isCa));
    if (policy != null) {
      builder.addExtension(
          Extension.certificatePolicies,
          false,
          new CertificatePolicies(
              new PolicyInformation(
                  new org.bouncycastle.asn1.ASN1ObjectIdentifier(policy.getValue()))));
    }
    val signer =
        new JcaContentSignerBuilder(signatureAlgorithm(cryptoSystem))
            .setProvider(BC.getSecurityProvider())
            .build(issuerKeys.getPrivate());
    return new JcaX509CertificateConverter()
        .setProvider(BC.getSecurityProvider())
        .getCertificate(builder.build(signer));
  }

  private record TestPki(X509Certificate ca, KeyPair caKeys, X509Certificate ee, KeyPair eeKeys) {}

  private static TestPki generatePki(CryptoSystem cryptoSystem, CertificateTypeOid eePolicy) {
    val caName = new X500Name("CN=GEM.KOMP-CA TEST-ONLY, O=gematik GmbH NOT-VALID, C=DE");
    val caKeys = generateKeyPair(cryptoSystem);
    val ca = buildCertificate(cryptoSystem, caName.toString(), caKeys, caName, caKeys, true, null);
    val eeKeys = generateKeyPair(cryptoSystem);
    val ee =
        buildCertificate(
            cryptoSystem,
            "CN=erp.fd.test TEST-ONLY, O=gematik GmbH NOT-VALID, C=DE",
            eeKeys,
            caName,
            caKeys,
            false,
            eePolicy);
    return new TestPki(ca, caKeys, ee, eeKeys);
  }

  @Test
  void shouldShareSingleBouncyCastleProvider() {
    val installed = Security.getProvider(BouncyCastleProvider.PROVIDER_NAME);
    assertNotNull(installed, "BC provider must be installed");
    assertInstanceOf(BouncyCastleProvider.class, installed);

    // gemLibPki's setBouncyCastleProvider() removes and re-inserts its own instance, so instance
    // identity with crypto-brick's provider is not guaranteed; class, origin jar and version are.
    assertSame(BC.getSecurityProvider().getClass(), installed.getClass());
    assertEquals(
        BC.getSecurityProvider().getClass().getProtectionDomain().getCodeSource().getLocation(),
        installed.getClass().getProtectionDomain().getCodeSource().getLocation(),
        "only one bcprov jar may be on the classpath");
    assertEquals(BC.getSecurityProvider().getVersionStr(), installed.getVersionStr());
    assertSame(installed, Security.getProviders()[0], "BC must stay at position 1");
    assertEquals(
        1,
        java.util.Arrays.stream(Security.getProviders())
            .filter(p -> BouncyCastleProvider.PROVIDER_NAME.equals(p.getName()))
            .count());

    // crypto-brick's security property survives gemLibPki's provider replacement
    assertEquals("true", Security.getProperty("org.bouncycastle.rsa.allow_unsafe_mod"));
  }

  @Test
  void shouldAgreeOnSha256Digest() throws Exception {
    val data = ResourceLoader.readFileFromResource(TSL_PATH).getBytes();
    val gemLibPki = GemLibPkiUtils.calculateSha256(data);
    val bc = MessageDigest.getInstance("SHA-256", BC.getSecurityProvider()).digest(data);
    assertArrayEquals(bc, gemLibPki);
  }

  @SneakyThrows
  @Test
  void shouldRoundTripTslCertificatesThroughGemLibPkiAndCryptoBrick() {
    assertEquals(12, tslCaCerts.size());
    for (val cert : tslCaCerts) {
      val bytes = GemLibPkiUtils.certToBytes(cert);
      val reread = assertDoesNotThrow(() -> CertReader.readX509(bytes));
      assertEquals(cert, reread);

      val wrapper = new X509CertificateWrapper(reread);
      assertEquals(new X509CertificateHolder(bytes), wrapper.toCertificateHolder());
      assertEquals(cert, wrapper.toCertificate());
      assertEquals("RSA".equals(cert.getPublicKey().getAlgorithm()), wrapper.isRsaEncryption());
      assertTrue(wrapper.getIssuerCN().orElseThrow().startsWith("GEM.RCA"));

      val base64 = GemLibPkiUtils.toMimeBase64NoLineBreaks(cert);
      assertArrayEquals(bytes, GemLibPkiUtils.decodeFromMimeBase64(base64));
    }
  }

  @SneakyThrows
  @ParameterizedTest
  @EnumSource(
      value = CryptoSystem.class,
      names = {"ECC_256", "RSA_2048"})
  void shouldAgreeOnCertificatePolicies(CryptoSystem cryptoSystem) {
    val pki = generatePki(cryptoSystem, CertificateTypeOid.OID_FD_SIG);

    val gemLibPkiPolicies = new Policies(pki.ee()).getPolicyOids();
    val cryptoBrickPolicy = new X509CertificateWrapper(pki.ee()).getCertificateTypeOid();

    assertEquals(Set.of(CertificateTypeOid.OID_FD_SIG.getValue()), gemLibPkiPolicies);
    assertEquals(CertificateTypeOid.OID_FD_SIG, cryptoBrickPolicy.orElseThrow());
    assertEquals(
        cryptoSystem == CryptoSystem.RSA_2048,
        new X509CertificateWrapper(pki.ee()).isRsaEncryption());
  }

  @SneakyThrows
  @ParameterizedTest
  @EnumSource(
      value = CryptoSystem.class,
      names = {"ECC_256", "RSA_2048"})
  void shouldGenerateAndVerifyOcspRequestAndResponse(CryptoSystem cryptoSystem) {
    val pki = generatePki(cryptoSystem, CertificateTypeOid.OID_FD_ENC);

    // gemLibPki produces BC types ...
    OCSPReq request = OcspRequestGenerator.generateSingleOcspRequest(pki.ee(), pki.ca());
    assertNotNull(request);
    assertEquals(1, request.getRequestList().length);
    assertEquals(
        pki.ee().getSerialNumber(),
        OcspUtils.getFirstSingleReq(request).getCertID().getSerialNumber());

    // ... which BC from crypto-brick's classpath can parse again
    val reparsed = new OCSPReq(request.getEncoded());
    assertEquals(request.getRequestList()[0].getCertID(), reparsed.getRequestList()[0].getCertID());
    assertTrue(
        OcspUtils.getFirstSingleReq(reparsed)
            .getCertID()
            .matchesIssuer(
                new X509CertificateHolder(pki.ca().getEncoded()),
                new org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder()
                    .setProvider(BC.getSecurityProvider())
                    .build()));

    val responder = generatePki(cryptoSystem, null);
    val generator =
        OcspResponseGenerator.builder()
            .signer(new P12Container(responder.ee(), responder.eeKeys().getPrivate()))
            .signerCaCert(responder.ca())
            .build();
    OCSPResp response = generator.generate(request, pki.ee(), pki.ca(), CertificateStatus.GOOD);
    assertEquals(OCSPResp.SUCCESSFUL, response.getStatus());

    val basic = OcspUtils.getBasicOcspResp(new OCSPResp(response.getEncoded()));
    val single = OcspUtils.getFirstSingleResp(response);
    assertEquals(pki.ee().getSerialNumber(), single.getCertID().getSerialNumber());
    assertEquals(CertificateStatus.GOOD, single.getCertStatus());

    val verifier =
        new JcaContentVerifierProviderBuilder()
            .setProvider(BC.getSecurityProvider())
            .build(responder.ee().getPublicKey());
    assertTrue(basic.isSignatureValid(verifier), "OCSP response signature must verify with BC");
  }
}
