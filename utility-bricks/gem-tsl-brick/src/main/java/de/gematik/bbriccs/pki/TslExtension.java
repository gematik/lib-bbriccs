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

import de.gematik.bbriccs.oid.GenericOid;
import de.gematik.bbriccs.oid.Oid;
import eu.europa.esig.trustedlist.jaxb.tsl.TSPServiceInformationType;
import java.util.List;
import org.w3c.dom.Element;

public record TslExtension(Oid oid) {

  public String numericOid() {
    return oid.getValue();
  }

  public String nodeName() {
    return oid.getDisplay();
  }

  /**
   * Two extensions are considered matching when they refer to the same numeric OID, regardless of
   * the concrete {@link Oid} implementation or its display name (e.g. a parsed {@link GenericOid}
   * with node name {@code oid_fd_enc} matches {@code CertificateTypeOid.OID_FD_ENC}).
   */
  public boolean matches(TslExtension other) {
    return other != null && this.numericOid().equals(other.numericOid());
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    // (*) record pattern here causes issues with spotless
    if (!(obj instanceof TslExtension other)) return false; // NOSONAR (*)
    return this.oid.isNumericallyEqual(other.oid);
  }

  @Override
  public int hashCode() {
    return oid.hashCode();
  }

  private static TslExtension from(List<Object> elements) {
    return from((Element) elements.get(0), (Element) elements.get(1));
  }

  public static TslExtension from(Element oid, Element value) {
    return from(oid.getTextContent(), value.getTextContent());
  }

  public static TslExtension from(String numericOid, String nodeName) {
    return from(new GenericOid(numericOid, nodeName));
  }

  public static TslExtension from(Oid oid) {
    return new TslExtension(oid);
  }

  public static List<TslExtension> toExtensions(
      TSPServiceInformationType tspServiceInformationType) {
    return tspServiceInformationType.getServiceInformationExtensions().getExtension().stream()
        .filter(
            ex ->
                ex.getContent().getFirst() instanceof Element
                    && ex.getContent().get(1) instanceof Element)
        .map(extension -> TslExtension.from(extension.getContent()))
        .toList();
  }
}
