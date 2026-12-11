/*
 * Copyright (c) 2010-2010 LinkedIn, Inc
 * Portions Copyright (c) 2011-2013 Yan Pujante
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


package org.linkedin.glu.agent.rest.client

import org.eclipse.jetty.client.HttpClient
import org.linkedin.groovy.util.config.Config
import org.linkedin.groovy.util.io.GroovyIOUtils
import org.linkedin.glu.agent.rest.common.TlsDefaults
import org.linkedin.util.codec.GluCodecs
import org.linkedin.util.security.KeyStores
import org.linkedin.util.codec.Codec
import org.linkedin.util.codec.CodecUtils
import org.restlet.Client
import org.restlet.data.Form
import org.restlet.data.Protocol
import org.restlet.engine.ssl.DefaultSslContextFactory
import org.restlet.engine.ssl.SslContextFactory
import org.restlet.ext.jetty.HttpClientHelper
import org.restlet.util.Series

import javax.net.ssl.SSLContext

/**
 * Client helper for https connections (based on the jetty 12 client connector since restlet 2.6
 * dropped the apache httpclient one). It uses the <code>SSLContext</code> provided in the context
 * attribute <code>sslContext</code> and does not verify host names (the agents use self signed
 * certificates and are identified by the certificate itself, not the host name).
 *
 * @author ypujante@linkedin.com
 */
class HttpsClientHelper extends HttpClientHelper
{
  // passwords in the configuration (AES-256-GCM)
  private static final Codec TWO_WAY_CODEC = GluCodecs.passwordCodec()

  HttpsClientHelper(Client client)
  {
    super(client);
    getProtocols().remove(Protocol.HTTP)
    if(client)
    {
      SSLContext sslContext = client.context.attributes['sslContext']
      if(sslContext)
      {
        // restlet looks for an instance in the 'sslContextFactory' attribute
        client.context.attributes['sslContextFactory'] = new FixedSslContextFactory(sslContext)
      }
    }
  }

  /**
   * Disables host name verification (equivalent of the <code>AllowAllHostnameVerifier</code> used
   * with the apache httpclient connector)
   */
  @Override
  protected HttpClient createHttpClient()
  {
    HttpClient httpClient = super.createHttpClient()
    httpClient.sslContextFactory?.endpointIdentificationAlgorithm = null
    return httpClient
  }

  public static def initSSLContext(def config)
  {
    Series params = new Form()

    // keystore
    getPrivateKeyStoreParams(config).each {k, v ->
        params.add(k, v)
    }

    // truststore
    getTrustStoreParams(config).each {k, v ->
        params.add(k, v)
    }

    params.add('enabledProtocols', TlsDefaults.ENABLED_PROTOCOLS)
    params.add('keyStoreType', TlsDefaults.KEYSTORE_TYPE)
    params.add('trustStoreType', TlsDefaults.KEYSTORE_TYPE)

    def sslContextFactory = new DefaultSslContextFactory()
    sslContextFactory.init(params)

    sslContextFactory.createSslContext()
  }

  private static Map getPrivateKeyStoreParams(def config)
  {
    def params = getKeyStoreParams(config, 'keystorePath')
    KeyStores.requirePKCS12(new File(params.keystorePath))
    return params
  }

  public static Map getKeyStoreParams(def config, String keyStorePathProp)
  {
    Map params = [:]

    // keystore
    params.put(keyStorePathProp,
               GroovyIOUtils.toFile(Config.getRequiredString(config, keyStorePathProp)).path)
    params.put('keystorePassword', getPassword(config, 'keystorePassword'))
    params.put('keyPassword', getPassword(config, 'keyPassword'))

    return params
  }

  private static Map getTrustStoreParams(def config)
  {
    Map params = [:]

    // truststore
    params.put('truststorePath',
               KeyStores.requirePKCS12(GroovyIOUtils.toFile(Config.getRequiredString(config, 'truststorePath'))).path)
    params.put('truststorePassword', getPassword(config, 'truststorePassword'))

    return params
  }

  private static String getPassword(def config, String name)
  {
    def password = Config.getRequiredString(config, name)

    if(Config.getOptionalBoolean(config, "${name}Encrypted", true))
    {
      def codec = config.codec ?: TWO_WAY_CODEC
      password = CodecUtils.decodeString(codec, password)
    }

    return password
  }
}

/**
 * Simple restlet ssl context factory which returns an already built ssl context
 */
class FixedSslContextFactory extends SslContextFactory
{
  private final SSLContext _sslContext

  FixedSslContextFactory(SSLContext sslContext)
  {
    _sslContext = sslContext
  }

  @Override
  SSLContext createSslContext() throws Exception
  {
    return _sslContext
  }

  @Override
  void init(Series parameters)
  {
    // nothing to do
  }
}
