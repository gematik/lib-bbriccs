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

package de.gematik.bbriccs.fhir.validation;

import static java.text.MessageFormat.format;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.context.support.IValidationSupport;
import ca.uhn.fhir.parser.IParser;
import ca.uhn.fhir.parser.LenientErrorHandler;
import ca.uhn.fhir.util.ClasspathUtil;
import com.google.common.base.Strings;
import com.google.common.reflect.ClassPath;
import com.google.common.reflect.ClassPath.ResourceInfo;
import de.gematik.bbriccs.fhir.EncodingType;
import de.gematik.bbriccs.fhir.conf.ProfileDto;
import de.gematik.bbriccs.fhir.conf.ProfileSettingsDto;
import de.gematik.bbriccs.fhir.conf.ProfilesConfigurator;
import de.gematik.bbriccs.fhir.conf.VersionParser;
import de.gematik.bbriccs.fhir.conf.exceptions.FhirConfigurationException;
import de.gematik.bbriccs.fhir.validation.support.ErrorMessageFilter;
import de.gematik.bbriccs.fhir.validation.support.IgnoredCodeSystemsSupport;
import de.gematik.bbriccs.fhir.validation.support.IgnoredValueSetsSupport;
import de.gematik.bbriccs.fhir.validation.support.PrePopulatedValidationSupportBrick;
import de.gematik.bbriccs.fhir.validation.support.ProfileValidationSupport;
import de.gematik.bbriccs.utils.ResourceLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.hl7.fhir.instance.model.api.IBaseResource;
import org.hl7.fhir.r4.model.CodeSystem;
import org.hl7.fhir.r4.model.NamingSystem;
import org.hl7.fhir.r4.model.StructureDefinition;
import org.hl7.fhir.r4.model.ValueSet;
import org.hl7.fhir.utilities.ByteProvider;
import org.hl7.fhir.utilities.npm.NpmPackage;

@Slf4j
public class ValidatorFhirFactory {

  static {
    /* this will force HAPI to produce error messages in English; by that we can filter messages reliably */
    Locale.setDefault(Locale.of("en", "DE"));
  }

  private ValidatorFhirFactory() {
    throw new IllegalAccessError("utility class");
  }

  public static ValidatorFhir createValidator() {
    val profileSettings = ProfilesConfigurator.getDefaultConfiguration();
    return createValidator(profileSettings.getProfileConfigurations());
  }

  public static ValidatorFhir createValidator(List<ProfileSettingsDto> profileSettings) {
    val cache = new HashMap<String, IValidationSupport>();
    if (profileSettings == null || profileSettings.isEmpty()) {
      throw new FhirConfigurationException(
          "FHIR Configuration does not contain any profile settings");
    } else if (profileSettings.size() == 1) {
      return createSingleProfileValidator(profileSettings.getFirst(), cache);
    }

    val validators =
        profileSettings.stream().map(it -> createSingleProfileValidator(it, cache)).toList();
    return new MultiProfileValidator(validators);
  }

  private static ProfiledValidator createSingleProfileValidator(
      ProfileSettingsDto profileSettings, HashMap<String, IValidationSupport> cache) {

    log.info("Create ProfiledValidator for PVIEW '{}'", profileSettings.getId());
    val ctx = FhirContext.forR4();
    val supports = create(ctx, profileSettings, cache);
    val errorFilter = new ErrorMessageFilter(profileSettings.getErrorFilter());
    return new ProfiledValidator(ctx, profileSettings.getId(), supports, errorFilter);
  }

  private static List<IValidationSupport> create(
      FhirContext ctx,
      ProfileSettingsDto profileSettings,
      HashMap<String, IValidationSupport> cache) {

    val ignoredCodeSystems =
        new IgnoredCodeSystemsSupport(
            ctx, profileSettings.getId(), profileSettings.getIgnoreCodeSystems());
    val ignoredValuesSets =
        new IgnoredValueSetsSupport(
            ctx, profileSettings.getId(), profileSettings.getIgnoreValueSets());

    val supports = new ArrayList<IValidationSupport>(profileSettings.getProfiles().size() + 1);
    supports.add(ignoredCodeSystems);
    supports.add(ignoredValuesSets);

    val profileSupports =
        profileSettings.getProfiles().stream()
            .map(profile -> create(cache, ctx, profile))
            .map(Builder::build)
            .toList();
    supports.addAll(profileSupports);
    return supports;
  }

  private static Builder create(
      Map<String, IValidationSupport> cache, FhirContext ctx, ProfileDto profile) {
    return new Builder(cache, ctx, profile);
  }

  private static class Builder {
    private final Map<String, StructureDefinition> structureDefinitions = new HashMap<>();
    private final Map<String, NamingSystem> namingSystems = new HashMap<>();
    private final Map<String, CodeSystem> codeSystems = new HashMap<>();
    private final Map<String, ValueSet> valueSets = new HashMap<>();

    private final Map<String, IValidationSupport> cache;
    private final FhirContext ctx;
    private final IParser jsonParser;
    private final IParser xmlParser;
    private final ProfileDto profile;

    private Builder(Map<String, IValidationSupport> cache, FhirContext ctx, ProfileDto profile) {
      this.cache = cache;
      this.ctx = ctx;
      this.jsonParser = ctx.newJsonParser().setParserErrorHandler(new LenientErrorHandler(false));
      this.xmlParser = ctx.newXmlParser().setParserErrorHandler(new LenientErrorHandler(false));
      this.profile = profile;
    }

    public IValidationSupport build() {
      if (Strings.isNullOrEmpty(profile.getSnapshot())) {
        log.trace("Build ValidationSupport for {} from unzipt files", profile.getName());
        return buildFromJsons();
      } else {
        if (Strings.isNullOrEmpty(profile.getName())) {
          // we have a snapshot tgz file but no profile name - extract from tgz filename
          val tokens = profile.getSnapshot().split("-");
          if (tokens.length >= 1) profile.setName(tokens[0]);
        }
        if (Strings.isNullOrEmpty(profile.getVersion())) {
          val pversion =
              VersionParser.parseVersion(profile.getSnapshot())
                  .orElseThrow(
                      () -> {
                        val msg =
                            format(
                                "Cannot extract version from package name: {0}",
                                profile.getSnapshot());
                        return new FhirConfigurationException(msg);
                      });
          profile.setVersion(pversion);
        }

        log.trace("Build ValidationSupport for {} from snapshot (as .tgz)", profile.getName());
        return buildFromSnapshot();
      }
    }

    private IValidationSupport buildFromSnapshot() {
      val classPath = format("classpath:fhir/profiles/{0}", profile.getSnapshot());
      return cache.computeIfAbsent(classPath, key -> loadPackageFromClasspath(profile, classPath));
    }

    @SneakyThrows
    public IValidationSupport loadPackageFromClasspath(ProfileDto pdto, String theClasspath) {
      val support = new PrePopulatedValidationSupportBrick(pdto, ctx);
      log.debug("|-> Loading NPM package from {} into cache", theClasspath);
      try (val is = ClasspathUtil.loadResourceAsStream(theClasspath)) {
        val pkg = NpmPackage.fromPackage(is);
        if (pkg.getFolders().containsKey("package")) {
          loadResourcesFromPackageInto(support, pkg);
          loadBinariesFromPackageInto(support, pkg);
        } else {
          log.warn("NPM package at {} does not contain a 'package' folder", pdto);
        }
      }
      support.lock();
      return support;
    }

    private void loadResourcesFromPackageInto(
        PrePopulatedValidationSupportBrick support, NpmPackage thePackage) {
      val packageFolder = thePackage.getFolders().get("package");
      val files = packageFolder.listFiles();

      for (val nextFile : files) {
        if (nextFile.toLowerCase(Locale.US).endsWith(".json")) {
          val input = new String(packageFolder.getContent().get(nextFile), StandardCharsets.UTF_8);
          val resource = jsonParser.parseResource(input);
          support.addResource(resource);
        }
      }
    }

    private void loadBinariesFromPackageInto(
        PrePopulatedValidationSupportBrick support, NpmPackage thePackage) throws IOException {
      val binaries = thePackage.list("other");
      for (val binaryName : binaries) {
        support.addBinary(
            ByteProvider.forStream(thePackage.load("other", binaryName)).getBytes(), binaryName);
      }
    }

    @SneakyThrows
    private IValidationSupport buildFromJsons() {
      // Note: fhir/profiles is a convention for the resource path of FHIR profiles
      val packageName =
          format("fhir/profiles/{0}-{1}/package", profile.getName(), profile.getVersion());

      ClassPath.from(ValidatorFhirFactory.class.getClassLoader()).getResources().stream()
          .filter(info -> info.getResourceName().startsWith(packageName))
          .filter(info -> !info.getResourceName().contains("package.json"))
          .filter(
              info ->
                  profile.getOmitProfiles().stream().noneMatch(info.getResourceName()::contains))
          .forEach(this::initProfile);

      return new ProfileValidationSupport(
          ctx, profile, structureDefinitions, namingSystems, codeSystems, valueSets);
    }

    private void initProfile(ResourceInfo info) {
      val profileContent = ResourceLoader.readFileFromResource(info.getResourceName());
      val fileSizeMb = profileContent.length() / (1024 * 1024);

      if (fileSizeMb > 1) {
        log.warn("Large profile ({} MB) detected - {}", fileSizeMb, info.getResourceName());
        log.warn(
            "\tThis might lead to excessive memory consumption: make sure you really need {} and"
                + " consider the ''omitProfiles'' option",
            info.getResourceName());
      } else {
        log.trace("Load profile ({} MB) - {}", fileSizeMb, info.getResourceName());
      }

      val parser =
          EncodingType.chooseAppropriateParser(
              info.getResourceName(), this.xmlParser, this.jsonParser);

      try {
        val resource = parser.parseResource(profileContent);
        this.addResource(resource);
      } catch (Exception e) {
        val message =
            format("Something went wrong while reading profile {0}", info.getResourceName());
        throw new FhirConfigurationException(message, e);
      }
    }

    private <T extends IBaseResource> void addResource(T resource) {
      val typeName = resource.fhirType();
      boolean added = true;
      switch (resource) {
        case StructureDefinition structureDefinition -> {
          val key = structureDefinition.getUrl();
          this.structureDefinitions.put(key, structureDefinition);
        }
        case NamingSystem namingSystem -> {
          val key = namingSystem.getUniqueId().getFirst().getValue();
          this.namingSystems.put(key, namingSystem);
        }
        case CodeSystem codeSystem -> {
          val key = codeSystem.getUrl();
          this.codeSystems.put(key, codeSystem);
        }
        case ValueSet valueSet -> {
          val key = valueSet.getUrl();
          this.valueSets.put(key, valueSet);
        }
        default -> {
          added = false;
          log.trace(
              "\tProfile-Resource of type {} ({}) is omitted",
              typeName,
              resource.getClass().getSimpleName());
        }
      }

      if (added) {
        log.trace("\tPut {} to profile {}", typeName, this.profile);
      }
    }
  }
}
