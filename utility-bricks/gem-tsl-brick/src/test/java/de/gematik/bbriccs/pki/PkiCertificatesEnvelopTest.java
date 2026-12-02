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
import de.gematik.pki.gemlibpki.commons.tsl.TslConverter;
import java.security.cert.X509Certificate;
import java.util.Base64;
import lombok.SneakyThrows;
import lombok.val;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PkiCertificatesEnvelopTest {

  private static final String TSL_PATH = "examples/ECC_RSA_TSLCerts.txt";

  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  private static X509Certificate caCert;
  private static X509Certificate rootCert;

  @BeforeAll
  static void setup() {
    val tsl =
        TslConverter.bytesToTslUnsigned(ResourceLoader.readFileFromResource(TSL_PATH).getBytes());
    val certs =
        new TslListWrapper(tsl).getFilteredForFDSicAndEncX509Certificates().stream().toList();
    caCert = certs.get(0);
    rootCert = certs.get(1);
  }

  @SneakyThrows
  private static String base64(X509Certificate cert) {
    return Base64.getEncoder().encodeToString(cert.getEncoded());
  }

  @Test
  void shouldDeserializeCertificates() {
    val json =
        """
        {
          "ca_certs": ["%s"],
          "add_roots": ["%s"]
        }
        """
            .formatted(base64(caCert), base64(rootCert));

    val envelop = MAPPER.readValue(json, PkiCertificatesEnvelop.class);

    assertEquals(1, envelop.getCaCerts().size());
    assertEquals(caCert, envelop.getCaCerts().iterator().next());
    assertEquals(1, envelop.getAddRoots().size());
    assertEquals(rootCert, envelop.getAddRoots().iterator().next());
  }

  @Test
  void shouldDeserializeMultipleCertificatesIntoSet() {
    val json =
        """
        {"ca_certs": ["%s", "%s", "%s"], "add_roots": []}
        """
            .formatted(base64(caCert), base64(rootCert), base64(caCert));

    val envelop = MAPPER.readValue(json, PkiCertificatesEnvelop.class);

    // duplicates collapse because the target type is a Set
    assertEquals(2, envelop.getCaCerts().size());
    assertTrue(envelop.getCaCerts().contains(caCert));
    assertTrue(envelop.getCaCerts().contains(rootCert));
    assertTrue(envelop.getAddRoots().isEmpty());
  }

  @Test
  void shouldFallbackToEmptySetsOnMissingProperties() {
    val envelop = MAPPER.readValue("{}", PkiCertificatesEnvelop.class);

    assertNotNull(envelop.getCaCerts());
    assertTrue(envelop.getCaCerts().isEmpty());
    assertNotNull(envelop.getAddRoots());
    assertTrue(envelop.getAddRoots().isEmpty());
  }

  @Test
  void shouldThrowOnInvalidCertificate() {
    val json =
        "{\"ca_certs\": [\"%s\"]}"
            .formatted(Base64.getEncoder().encodeToString("not a cert".getBytes()));
    assertThrows(Exception.class, () -> MAPPER.readValue(json, PkiCertificatesEnvelop.class));
  }
}
