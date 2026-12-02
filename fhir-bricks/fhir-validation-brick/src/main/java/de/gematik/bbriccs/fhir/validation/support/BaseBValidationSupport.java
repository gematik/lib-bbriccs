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

package de.gematik.bbriccs.fhir.validation.support;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.context.support.ConceptValidationOptions;
import ca.uhn.fhir.context.support.IValidationSupport;
import ca.uhn.fhir.context.support.ValidateCodeRequest;
import ca.uhn.fhir.context.support.ValidationSupportContext;
import de.gematik.bbriccs.fhir.conf.ProfileDto;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.hl7.fhir.common.hapi.validation.support.BaseValidationSupport;
import org.hl7.fhir.instance.model.api.IBaseResource;
import org.hl7.fhir.r4.model.ValueSet;

@Slf4j
public class BaseBValidationSupport extends BaseValidationSupport implements IValidationSupport {

  protected final ProfileDto profile;

  protected BaseBValidationSupport(FhirContext theContext, ProfileDto profile) {
    super(theContext);
    this.profile = profile;
  }

  /**
   * Validates that the given code exists and if possible returns a display name. This method is
   * called to check codes which are found in "example" binding fields (e.g. <code>Observation.code
   * </code>) in the default profile.
   *
   * @param theValidationSupportContext The validation support module will be passed in to this
   *     method. This is convenient in cases where the operation needs to make calls to other method
   *     in the support chain, so that they can be passed through the entire chain. Implementations
   *     of this interface may always safely ignore this parameter.
   * @param theOptions The options for the validation operation. This may be used to control how the
   *     validation is performed
   * @param theCodeSystem The code system, e.g. "<code>http://loinc.org</code>"
   * @param theCode The code, e.g. "<code>1234-5</code>"
   * @param theDisplay The display name, if it should also be validated
   * @param theValueSet The ValueSet to validate against. Must not be null, and must be a ValueSet
   *     resource.
   * @return Returns a validation result object, or <code>null</code> if this validation support
   *     module can not handle this kind of request
   */
  @Override
  public IValidationSupport.CodeValidationResult validateCodeInValueSet(
      ValidationSupportContext theValidationSupportContext,
      ConceptValidationOptions theOptions,
      String theCodeSystem,
      String theCode,
      String theDisplay,
      @NonNull IBaseResource theValueSet) {

    if (theValueSet instanceof ValueSet vs) {
      /*
        whenever a CodeSystem gets "ignored" e.g. by IgnoreCodeSystemSupport, we end up getting the code to validate
         embedded within the ValueSet's ConceptSet. So when talking about "ignoring a CodeSystem" we actually validate the code against itself here.
         This is a workaround to make "ignore" codes from a ValueSet which belong to CodeSystems ignored by e.g. IgnoreCodeSystemSupport.

         Step 1: try to validate code normally with pre-populated
         if that fails, try to find the code in the ValueSet's compose/include/concept list
      */
      val superResult =
          Optional.ofNullable(
              super.validateCodeInValueSet(
                  theValidationSupportContext,
                  theOptions,
                  theCodeSystem,
                  theCode,
                  theDisplay,
                  theValueSet));
      if (superResult.isPresent()) {
        logValidationEvent("CodeValidationSuper", vs.getUrl(), superResult.get().getCode());
        return superResult.get();
      }

      val includedConceptResult =
          vs.getCompose().getInclude().stream()
              .flatMap(it -> it.getConcept().stream())
              .filter(it -> theCode.equals(it.getCode()))
              .map(it -> new CodeValidationResult().setCode(theCode).setDisplay(theDisplay))
              .findFirst()
              .orElseGet(
                  () ->
                      this.validateCode(
                          theValidationSupportContext,
                          theOptions,
                          new ValidateCodeRequest(
                              theCodeSystem, null, theCode, theDisplay, vs.getUrl())));

      if (includedConceptResult != null)
        logValidationEvent(
            "CodeValidationIncludedConcept", vs.getUrl(), String.valueOf(includedConceptResult));
      else
        log.trace(
            "Code {} from system {} not found in ValueSet {} during validation in {}",
            theCode,
            theCodeSystem,
            vs.getUrl(),
            profile);

      return includedConceptResult;
    }

    // this should never happen because theValueSet MUST be always a Value
    return super.validateCodeInValueSet(
        theValidationSupportContext, theOptions, theCodeSystem, theCode, theDisplay, theValueSet);
  }

  protected void logValidationEvent(String event, String type, String input) {
    log.debug("-> {} {} {} in {}  [{}]", event, type, input, profile, this);
  }
}
