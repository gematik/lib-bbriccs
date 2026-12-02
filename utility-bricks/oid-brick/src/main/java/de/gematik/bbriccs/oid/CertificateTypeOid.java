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

import static java.text.MessageFormat.*;

import java.util.*;
import lombok.*;

/**
 * Certificate type OIDs (gemSpec_PKI "certificateType", carried in the admission extension) from
 * the arc 1.2.276.0.76.4 (identifizierungsmechanismen) of the German healthcare OID tree.
 */
@AllArgsConstructor
@Getter
public enum CertificateTypeOid implements Oid {
  OID_EGK_ENCV("CH.ENCV", "1.2.276.0.76.4.69"),
  OID_EGK_AUT("CH.AUT", "1.2.276.0.76.4.70"),
  OID_HBA_QES("HP.QES", "1.2.276.0.76.4.72"),
  OID_HBA_ENC("HP.ENC", "1.2.276.0.76.4.74"),
  OID_HBA_AUT("HP.AUT", "1.2.276.0.76.4.75"),
  OID_SMC_B_ENC("HCI.ENC", "1.2.276.0.76.4.76"),
  OID_SMC_B_AUT("HCI.AUT", "1.2.276.0.76.4.77"),
  OID_SMC_B_OSIG("HCI.OSIG", "1.2.276.0.76.4.78"),
  OID_FD_ENC("FD.ENC", "1.2.276.0.76.4.202"),
  OID_FD_SIG("FD.SIG", "1.2.276.0.76.4.203"),
  OID_EGK_AUT_ALT("CH.AUT", "1.2.276.0.76.4.212"),
  ;
  private final String type;

  private final String value;

  public static Optional<CertificateTypeOid> getByOid(String oid) {
    return Oid.fromString(CertificateTypeOid.class, oid);
  }

  public String asCertType() {
    return format("C.{0}", type);
  }

  @Override
  public String getDisplay() {
    return asCertType();
  }

  @Override
  public String toString() {
    return format("Name: {0} Type: {1} Oid: {2}", name(), type, value);
  }
}
