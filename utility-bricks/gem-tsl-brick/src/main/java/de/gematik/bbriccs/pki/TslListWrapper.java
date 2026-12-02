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

import de.gematik.bbriccs.oid.CertificateTypeOid;
import de.gematik.pki.gemlibpki.commons.tsl.TslInformationProvider;
import eu.europa.esig.trustedlist.jaxb.tsl.TSLSchemeInformationType;
import eu.europa.esig.trustedlist.jaxb.tsl.TSPType;
import eu.europa.esig.trustedlist.jaxb.tsl.TrustServiceProviderListType;
import eu.europa.esig.trustedlist.jaxb.tsl.TrustStatusListType;
import java.io.ByteArrayInputStream;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.val;

public class TslListWrapper {
  private final TrustStatusListType trustStatusListType;
  private final TslInformationProvider tslInformationProvider;

  // computation of fdCaCerts is lazy, because it is not needed for all tests and can be expensive
  @Getter(lazy = true, value = AccessLevel.PRIVATE)
  private final Set<X509Certificate> fdCaCerts = computeFdCaCerts();

  public TslListWrapper(TrustStatusListType trustStatusListType) {
    this.trustStatusListType = trustStatusListType;
    this.tslInformationProvider = new TslInformationProvider(this.trustStatusListType);
  }

  @SneakyThrows
  private static X509Certificate getX509Cert(byte[] certPem) {
    val certificateFactory = CertificateFactory.getInstance("X.509");
    return (X509Certificate)
        certificateFactory.generateCertificate(new ByteArrayInputStream(certPem));
  }

  public TslInformationProvider getProvider() {
    return this.tslInformationProvider;
  }

  public Set<X509Certificate> getFilteredForFDSicAndEncX509Certificates() {
    return getFdCaCerts();
  }

  private Set<X509Certificate> computeFdCaCerts() {
    val extOidFdEnc = new TslExtension(CertificateTypeOid.OID_FD_ENC);
    val extOidFdSig = new TslExtension(CertificateTypeOid.OID_FD_SIG);
    return Set.copyOf(getFilteredCaList(extOidFdEnc, extOidFdSig));
  }

  public Set<X509Certificate> getFilteredCaList(
      TslExtension extOidFdEnc, TslExtension extOidFdSig) {
    return getFilteredCaList(this.getProvider(), extOidFdEnc, extOidFdSig);
  }

  private Set<X509Certificate> getFilteredCaList(
      TslInformationProvider tslIP, TslExtension extOidFdEnc, TslExtension extOidFdSig) {

    val tspServiceList = tslIP.getTspServices();
    val erpTspServices =
        tspServiceList.stream()
            .filter(
                it -> {
                  val si = it.getTspServiceType().getServiceInformation();
                  val identifier = si.getServiceTypeIdentifier();
                  val extensions = TslExtension.toExtensions(si);
                  return "http://uri.etsi.org/TrstSvc/Svctype/CA/PKC".equals(identifier)
                      && extensions.stream()
                          .anyMatch(ext -> ext.matches(extOidFdEnc) || ext.matches(extOidFdSig));
                })
            .toList();
    val caCertList = new HashSet<X509Certificate>();
    erpTspServices.forEach(
        it ->
            it.getTspServiceType()
                .getServiceInformation()
                .getServiceDigitalIdentity()
                .getDigitalId()
                .forEach(digitalId -> caCertList.add(getX509Cert(digitalId.getX509Certificate()))));
    return caCertList;
  }

  @Override
  public String toString() {
    val scheme = Optional.ofNullable(trustStatusListType.getSchemeInformation());
    val tsps =
        Optional.ofNullable(trustStatusListType.getTrustServiceProviderList())
            .map(TrustServiceProviderListType::getTrustServiceProvider)
            .orElse(List.of());
    val services =
        tsps.stream()
            .map(TSPType::getTSPServices)
            .filter(java.util.Objects::nonNull)
            .mapToInt(it -> it.getTSPService().size())
            .sum();

    return "TSL[seq=%s, issued=%s, nextUpdate=%s, operator=%s, tsps=%d, services=%d, fdCaCerts=%d]"
        .formatted(
            schemeValue(scheme, TSLSchemeInformationType::getTSLSequenceNumber),
            schemeValue(scheme, TSLSchemeInformationType::getListIssueDateTime),
            schemeValue(
                scheme, si -> si.getNextUpdate() != null ? si.getNextUpdate().getDateTime() : null),
            schemeValue(
                scheme,
                si ->
                    si.getSchemeOperatorName() != null
                            && !si.getSchemeOperatorName().getName().isEmpty()
                        ? si.getSchemeOperatorName().getName().getFirst().getValue()
                        : null),
            tsps.size(),
            services,
            services > 0 ? getFilteredForFDSicAndEncX509Certificates().size() : 0);
  }

  private static String schemeValue(
      Optional<TSLSchemeInformationType> scheme,
      Function<TSLSchemeInformationType, Object> getter) {
    return scheme.map(getter).map(Object::toString).orElse("n/a");
  }
}
