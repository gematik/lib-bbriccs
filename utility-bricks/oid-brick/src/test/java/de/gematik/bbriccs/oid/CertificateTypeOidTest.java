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

package de.gematik.bbriccs.oid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.*;
import org.junit.jupiter.api.*;

class CertificateTypeOidTest {

  @Test
  void walkThroughLiterals() {
    Arrays.stream(CertificateTypeOid.values()).forEach(x -> assertNotNull(x.toString()));
  }

  @Test
  void shouldReturnCorrectOid() {
    assertEquals(
        CertificateTypeOid.OID_EGK_AUT,
        CertificateTypeOid.getByOid("1.2.276.0.76.4.70").orElseThrow());
  }

  @Test
  void shouldReturnCertTypeLiteral() {
    assertEquals("C.CH.AUT", CertificateTypeOid.OID_EGK_AUT.getDisplay());
  }

  @Test
  void shouldResolveFdAndEncvOids() {
    assertEquals(
        CertificateTypeOid.OID_FD_ENC,
        CertificateTypeOid.getByOid("1.2.276.0.76.4.202").orElseThrow());
    assertEquals(
        CertificateTypeOid.OID_FD_SIG,
        CertificateTypeOid.getByOid("1.2.276.0.76.4.203").orElseThrow());
    assertEquals(
        CertificateTypeOid.OID_EGK_ENCV,
        CertificateTypeOid.getByOid("1.2.276.0.76.4.69").orElseThrow());
    assertEquals("C.FD.ENC", CertificateTypeOid.OID_FD_ENC.getDisplay());
    assertEquals("C.FD.SIG", CertificateTypeOid.OID_FD_SIG.getDisplay());
    assertEquals("C.CH.ENCV", CertificateTypeOid.OID_EGK_ENCV.getDisplay());
  }
}
