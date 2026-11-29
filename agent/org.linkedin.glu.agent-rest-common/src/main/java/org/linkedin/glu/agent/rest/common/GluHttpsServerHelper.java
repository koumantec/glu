/*
 * Copyright (c) 2026 Yan Pujante
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package org.linkedin.glu.agent.rest.common;

import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.SecureRequestCustomizer;
import org.restlet.Server;
import org.restlet.ext.jetty.HttpsServerHelper;

/**
 * Jetty 12 automatically adds a {@link SecureRequestCustomizer} to https connectors which, by
 * default, rejects (<code>400: Invalid SNI</code>) any request whose host does not match the
 * certificate of the server. The agents are reached by ip or host name (see
 * <code>glu.agent.hostnameFactory</code>) and the glu certificates are not tied to a host (they
 * are used for mutual authentication) so this check is disabled (as it was with jetty 9).
 */
public class GluHttpsServerHelper extends HttpsServerHelper
{
  public GluHttpsServerHelper(Server server)
  {
    super(server);
  }

  @Override
  protected HttpConfiguration createHttpConfiguration()
  {
    HttpConfiguration configuration = super.createHttpConfiguration();
    SecureRequestCustomizer customizer = configuration.getCustomizer(SecureRequestCustomizer.class);
    if(customizer == null)
    {
      customizer = new SecureRequestCustomizer();
      configuration.addCustomizer(customizer);
    }
    customizer.setSniHostCheck(false);
    return configuration;
  }
}
