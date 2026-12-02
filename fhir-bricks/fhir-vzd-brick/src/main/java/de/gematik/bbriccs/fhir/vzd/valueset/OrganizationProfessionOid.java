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

import de.gematik.bbriccs.fhir.coding.FromValueSet;
import de.gematik.bbriccs.fhir.coding.exceptions.InvalidValueSetException;
import de.gematik.bbriccs.fhir.vzd.VzdCodeSystem;
import de.gematik.bbriccs.oid.ProfessionOid;
import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.hl7.fhir.r4.model.CodeableConcept;

/**
 * FHIR ValueSet binding for the institution profession OIDs used by the VZD
 * (OrganizationProfessionOID).
 *
 * <p>The OID values and their display names are maintained solely in {@link ProfessionOid}; each
 * constant here only references its counterpart there and adds the FHIR code system.
 */
@Getter
@RequiredArgsConstructor
public enum OrganizationProfessionOid implements FromValueSet {
  BS_ARZT(ProfessionOid.BS_ARZT),
  ZAHNARZTPRAXIS(ProfessionOid.ZAHNARZTPRAXIS),
  BS_PSYCHOTHERAPEUT(ProfessionOid.BS_PSYCHOTHERAPEUT),
  KRANKENHAUS(ProfessionOid.KRANKENHAUS),
  OEFFENTLICHE_APOTHEKE(ProfessionOid.OEFFENTLICHE_APOTHEKE),
  KRANKENHAUSAPOTHEKE(ProfessionOid.KRANKENHAUSAPOTHEKE),
  BUNDESWEHRAPOTHEKE(ProfessionOid.BUNDESWEHRAPOTHEKE),
  BS_MOBILE_RETTUNGSDIENST(ProfessionOid.BS_MOBILE_RETTUNGSDIENST),
  BS_GEMATIK(ProfessionOid.BS_GEMATIK),
  BS_KOSTENTRAEGER(ProfessionOid.BS_KOSTENTRAEGER),
  BS_VERTRAGSZAHNAERZTE(ProfessionOid.BS_VERTRAGSZAHNAERZTE),
  ADV_KTR(ProfessionOid.ADV_KTR),
  BS_KASSENAERZTLICHE_VEREINIGUNG(ProfessionOid.BS_KASSENAERZTLICHE_VEREINIGUNG),
  BS_GKV_SPITZENVERBAND(ProfessionOid.BS_GKV_SPITZENVERBAND),
  BS_APOTHEKERVERBAND(ProfessionOid.BS_APOTHEKERVERBAND),
  BS_DEUTSCHER_APOTHEKERVERBAND(ProfessionOid.BS_DEUTSCHER_APOTHEKERVERBAND),
  BS_MITGLIEDSVERBAND_KRANKENHAEUSER(ProfessionOid.BS_MITGLIEDSVERBAND_KRANKENHAEUSER),
  BS_KRANKENHAUS_TRUSTCENTER(ProfessionOid.BS_KRANKENHAUS_TRUSTCENTER),
  BS_DEUTSCHE_KRANKENHAUSGESELLSCHAFT(ProfessionOid.BS_DEUTSCHE_KRANKENHAUSGESELLSCHAFT),
  BS_BUNDESAERZTEKAMMER(ProfessionOid.BS_BUNDESAERZTEKAMMER),
  BS_AERZTEKAMMER(ProfessionOid.BS_AERZTEKAMMER),
  BS_ZAHNAERZTEKAMMER(ProfessionOid.BS_ZAHNAERZTEKAMMER),
  BS_KASSENAERZTLICHE_BUNDESVEREINIGUNG(ProfessionOid.BS_KASSENAERZTLICHE_BUNDESVEREINIGUNG),
  BS_BUNDESZAHNAERZTEKAMMER(ProfessionOid.BS_BUNDESZAHNAERZTEKAMMER),
  BS_KASSENZAHNAERZTLICHE_BUNDESVEREINIGUNG(
      ProfessionOid.BS_KASSENZAHNAERZTLICHE_BUNDESVEREINIGUNG),
  BS_PFLEGE(ProfessionOid.BS_PFLEGE),
  BS_GEBURTSHILFE(ProfessionOid.BS_GEBURTSHILFE),
  BS_PHYSIOTHERAPIE(ProfessionOid.BS_PHYSIOTHERAPIE),
  BS_AUGENOPTIKER(ProfessionOid.BS_AUGENOPTIKER),
  BS_HOERAKUSTIKER(ProfessionOid.BS_HOERAKUSTIKER),
  BS_ORTHOPAEDIESCHUHMACHER(ProfessionOid.BS_ORTHOPAEDIESCHUHMACHER),
  BS_ORTHOPAEDIETECHNIKER(ProfessionOid.BS_ORTHOPAEDIETECHNIKER),
  BS_ZAHNTECHNIKER(ProfessionOid.BS_ZAHNTECHNIKER),
  RETTUNGSLEITSTELLE(ProfessionOid.RETTUNGSLEITSTELLE),
  BS_SANITAETSDIENST_BUNDESWEHR(ProfessionOid.BS_SANITAETSDIENST_BUNDESWEHR),
  BS_OEFFENTLICHER_GESUNDHEITSDIENST(ProfessionOid.BS_OEFFENTLICHER_GESUNDHEITSDIENST),
  BS_ARBEITSMEDIZIN(ProfessionOid.BS_ARBEITSMEDIZIN),
  BS_VORSORGE_REHABILITATION(ProfessionOid.BS_VORSORGE_REHABILITATION),
  BS_PFLEGEBERATUNG(ProfessionOid.BS_PFLEGEBERATUNG),
  BS_PSYCHOTHERAPEUTENKAMMER(ProfessionOid.BS_PSYCHOTHERAPEUTENKAMMER),
  BS_BUNDESPSYCHOTHERAPEUTENKAMMER(ProfessionOid.BS_BUNDESPSYCHOTHERAPEUTENKAMMER),
  BS_LANDESAPOTHEKERKAMMER(ProfessionOid.BS_LANDESAPOTHEKERKAMMER),
  BS_BUNDESAPOTHEKERKAMMER(ProfessionOid.BS_BUNDESAPOTHEKERKAMMER),
  BS_GESUNDHEITSBERUFEREGISTER(ProfessionOid.BS_GESUNDHEITSBERUFEREGISTER),
  BS_HANDWERKSKAMMER(ProfessionOid.BS_HANDWERKSKAMMER),
  BS_REGISTER_GESUNDHEITSDATEN(ProfessionOid.BS_REGISTER_GESUNDHEITSDATEN),
  BS_ABRECHNUNGSDIENSTLEISTER(ProfessionOid.BS_ABRECHNUNGSDIENSTLEISTER),
  BS_PKV_VERBAND(ProfessionOid.BS_PKV_VERBAND),
  EPA_KTR_ZUGRIFFSAUTORISIERUNG(ProfessionOid.EPA_KTR_ZUGRIFFSAUTORISIERUNG),
  PRAXIS_ERGOTHERAPIE(ProfessionOid.PRAXIS_ERGOTHERAPIE),
  PRAXIS_LOGOPAEDIE(ProfessionOid.PRAXIS_LOGOPAEDIE),
  PRAXIS_PODOLOGIE(ProfessionOid.PRAXIS_PODOLOGIE),
  PRAXIS_ERNAEHRUNGSTHERAPIE(ProfessionOid.PRAXIS_ERNAEHRUNGSTHERAPIE),
  DIGA(ProfessionOid.DIGA),
  BS_WEITERE_KOSTENTRAEGER(ProfessionOid.BS_WEITERE_KOSTENTRAEGER),
  ORG_GESUNDHEITSVERSORGUNG(ProfessionOid.ORG_GESUNDHEITSVERSORGUNG),
  KIM_ANBIETER(ProfessionOid.KIM_ANBIETER),
  NCPEH_FACHDIENST(ProfessionOid.NCPEH_FACHDIENST),
  TIM_ANBIETER(ProfessionOid.TIM_ANBIETER),
  OMBUDSSTELLE_KTR(ProfessionOid.OMBUDSSTELLE_KTR),
  BS_AUGENOPTIKER_HOERAKUSTIKER(ProfessionOid.BS_AUGENOPTIKER_HOERAKUSTIKER),
  BS_ORTHOPAEDIESCHUHMACHER_ORTHOPAEDIETECHNIKER(
      ProfessionOid.BS_ORTHOPAEDIESCHUHMACHER_ORTHOPAEDIETECHNIKER),
  BS_HILFSMITTELERBRINGER(ProfessionOid.BS_HILFSMITTELERBRINGER),
  BS_SOZIOTHERAPIE(ProfessionOid.BS_SOZIOTHERAPIE);

  public static final VzdCodeSystem CODE_SYSTEM = VzdCodeSystem.ORG_PROFESSION_OID;

  private final ProfessionOid oid;

  @Override
  public String getCode() {
    return oid.getValue();
  }

  @Override
  public String getDisplay() {
    return oid.getDisplay();
  }

  @Override
  public VzdCodeSystem getCodeSystem() {
    return CODE_SYSTEM;
  }

  public static OrganizationProfessionOid from(ProfessionOid oid) {
    return Arrays.stream(values())
        .filter(v -> v.oid == oid)
        .findFirst()
        .orElseThrow(
            () -> new InvalidValueSetException(OrganizationProfessionOid.class, oid.getValue()));
  }

  public static OrganizationProfessionOid from(CodeableConcept codeableConcept) {
    val code = codeableConcept.getCodingFirstRep().getCode();
    return Arrays.stream(values())
        .filter(v -> v.getCode().equals(code))
        .findFirst()
        .orElseThrow(() -> new InvalidValueSetException(OrganizationProfessionOid.class, code));
  }

  public static boolean matches(CodeableConcept codeableConcept) {
    return CODE_SYSTEM.matches(codeableConcept);
  }
}
