/*
 * Copyright (c) 2026 the glu authors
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

/**
 * TLS defaults shared by the agent (server) and its clients (console, agent-cli).
 */
public final class TlsDefaults
{
  /**
   * Only TLS 1.3 and TLS 1.2 are enabled (space separated list, restlet
   * <code>enabledProtocols</code> parameter)
   */
  public static final String ENABLED_PROTOCOLS = "TLSv1.3 TLSv1.2";

  /**
   * PKCS12 keystores only (the format of the file is checked with
   * <code>org.linkedin.util.security.KeyStores.requirePKCS12</code>)
   */
  public static final String KEYSTORE_TYPE = "PKCS12";

  private TlsDefaults()
  {
  }
}
