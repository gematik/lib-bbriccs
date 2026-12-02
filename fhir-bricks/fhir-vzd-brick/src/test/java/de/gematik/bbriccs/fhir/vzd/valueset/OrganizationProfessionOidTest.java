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

package de.gematik.bbriccs.fhir.vzd.valueset;

import static org.junit.jupiter.api.Assertions.*;

import de.gematik.bbriccs.fhir.coding.exceptions.InvalidValueSetException;
import de.gematik.bbriccs.fhir.vzd.VzdCodeSystem;
import de.gematik.bbriccs.oid.ProfessionOid;
import lombok.val;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.junit.jupiter.api.Test;

class OrganizationProfessionOidTest {

  @Test
  void shouldReturnEmptyOnMissingCoding() {
    val cc = new CodeableConcept();
    assertThrows(InvalidValueSetException.class, () -> OrganizationProfessionOid.from(cc));
  }

  @Test
  void shouldParseFromGenericProfessionOid() {
    val poid = ProfessionOid.KRANKENHAUSAPOTHEKE;
    val opoid = assertDoesNotThrow(() -> OrganizationProfessionOid.from(poid));
    assertEquals(poid.getValue(), opoid.getCode());

    // just for coverage
    assertEquals(VzdCodeSystem.ORG_PROFESSION_OID, opoid.getCodeSystem());
  }

  @Test
  void shouldParseToUnknownOnMissingProfessionOid() {
    val poid = ProfessionOid.BS_FRISOER;
    assertThrows(InvalidValueSetException.class, () -> OrganizationProfessionOid.from(poid));
  }
}
