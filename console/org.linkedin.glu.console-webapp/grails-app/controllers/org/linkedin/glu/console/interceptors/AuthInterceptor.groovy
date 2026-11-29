/*
 * Copyright (c) 2010-2010 LinkedIn, Inc
 * Portions Copyright (c) 2011 Yan Pujante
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

package org.linkedin.glu.console.interceptors

import jakarta.servlet.http.HttpServletResponse
import org.apache.shiro.SecurityUtils
import org.apache.shiro.authc.UsernamePasswordToken
import org.apache.shiro.subject.Subject
import org.linkedin.glu.console.domain.RoleName
import org.linkedin.glu.groovy.utils.plugins.PluginService
import org.linkedin.glu.orchestration.engine.user.UserService
import org.slf4j.Logger
import org.slf4j.LoggerFactory

/**
 * Authentication / authorization of every request (was <code>AuthFilters</code> with the grails
 * shiro plugin).
 *
 * - <code>/rest/**</code>: basic authentication, the role is defined per http method in the url
 *   mappings (<code>__roles</code>)
 * - everything else (except the <code>auth</code> controller): the user must be logged in and the
 *   role is defined in the url mappings (<code>__role</code>)
 *
 * The plugins (<code>UserService.restAuthenticateAndAuthorize</code> and
 * <code>UserService.authorize</code>) receive this interceptor as the <code>filter</code> argument.
 */
class AuthInterceptor
{
  public static final String MODULE = AuthInterceptor.class.getName()
  public static final Logger log = LoggerFactory.getLogger(MODULE);

  int order = HIGHEST_PRECEDENCE + 100

  PluginService pluginService

  /**
   * kept for backward compatibility with plugins (Grails 2 filters had a name)
   */
  String name

  AuthInterceptor()
  {
    // static resources (src/main/webapp, served under /static) do not go through a controller:
    // no authentication needed (the login page uses them) and no hibernate session
    matchAll().excludes(uri: '/static/**')
  }

  boolean before()
  {
    def subject = SecurityUtils.getSubject()
    if(subject?.principal)
      request.user = [username: subject.principal]

    if(isRestRequest())
      return beforeRest()
    else
      return beforeUI()
  }

  boolean after() { true }

  void afterView() {}

  protected boolean isRestRequest()
  {
    String uri = request.requestURI - request.contextPath
    return uri == '/rest' || uri.startsWith('/rest/')
  }

  def onUnauthorized(subject, filter)
  {
    if(filter.name == 'rest')
      filter.response.sendError HttpServletResponse.SC_UNAUTHORIZED
    else
      filter.redirect(controller: "auth", action: "unauthorized")
  }

  protected boolean beforeRest()
  {
    name = 'rest'
    request.isRestRequest = true

    def res = pluginService.executePrePostMethods(UserService,
                                                  "restAuthenticateAndAuthorize",
                                                  [filter: this]) { args ->
      if(args.pluginResult != null)
        return args.pluginResult

      def authString = request.getHeader('Authorization')
      if(authString)
      {
        try
        {
          def encodedPair = authString - 'Basic '
          def decodedPair =  new String(encodedPair.decodeBase64(), 'UTF-8')
          def credentials = decodedPair.split(':', 2)
          SecurityUtils.subject.login(new UsernamePasswordToken(credentials[0],
                                                                credentials[1]))
          request.user = [username: SecurityUtils.subject.principal]
        }
        catch(Exception e)
        {
          log.warn "Authorization failure: ${e.message}"
          if(log.isDebugEnabled())
            log.debug('Authorization failure', e)
          response.sendError HttpServletResponse.SC_UNAUTHORIZED
          return false
        }
      }
      else
      {
        if(log.isDebugEnabled())
          log.debug('No Authorization header')
        response.sendError HttpServletResponse.SC_UNAUTHORIZED
        return false
      }

      pluginService.executePrePostMethods(UserService,
                                          "authorize",
                                          [filter: this]) { args2 ->
        if(args2.pluginResult != null)
          return args2.pluginResult

        def minRoleToProceed = params.__roles?.getAt(request.method)
        if(!minRoleToProceed)
        {
          minRoleToProceed = RoleName.ADMIN
        }
        accessControl(minRoleToProceed)
      }
    }

    return res as boolean
  }

  protected boolean beforeUI()
  {
    name = 'ui'

    switch(controllerName)
    {
      case "auth":
        // no restriction => always allowed
        return true

      default:
        def res = pluginService.executePrePostMethods(UserService,
                                                      "authorize",
                                                      [filter: this]) { args ->

          if(args.pluginResult != null)
            return args.pluginResult

          def minRoleToProceed = params.__role
          if(!minRoleToProceed)
          {
            minRoleToProceed = RoleName.ADMIN
          }
          accessControl(minRoleToProceed)
        }
        return res as boolean
    }
  }

  /**
   * Same semantic as the (grails 2) shiro plugin <code>accessControl { role(...) }</code>: the
   * user must be authenticated (or remembered) otherwise he gets redirected to the login page
   * (401 for rest), then he must have the role.
   */
  protected boolean accessControl(def role)
  {
    Subject subject = SecurityUtils.subject

    if(!subject?.principal || !(subject.authenticated || subject.remembered))
    {
      if(request.isRestRequest)
      {
        response.sendError HttpServletResponse.SC_UNAUTHORIZED
      }
      else
      {
        String targetUri = request.forwardURI - request.contextPath
        if(request.queryString)
          targetUri = "${targetUri}?${request.queryString}"
        redirect(controller: 'auth', action: 'login', params: [targetUri: targetUri])
      }
      return false
    }

    if(!subject.hasRole(role.toString()))
    {
      onUnauthorized(subject, this)
      return false
    }

    return true
  }
}
