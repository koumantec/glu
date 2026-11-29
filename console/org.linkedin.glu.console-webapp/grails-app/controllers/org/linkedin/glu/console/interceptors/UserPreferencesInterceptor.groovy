/*
 * Copyright (c) 2011-2013 Yan Pujante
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

import org.linkedin.glu.grails.utils.ConsoleConfig
import org.linkedin.glu.grails.utils.ConsoleHelper
import org.linkedin.glu.orchestration.engine.fabric.FabricService
import org.linkedin.glu.orchestration.engine.system.SystemService
import org.linkedin.glu.provisioner.core.model.SystemModel
import org.linkedin.glu.orchestration.engine.fabric.Fabric

import org.linkedin.glu.orchestration.engine.session.UserSession
import org.linkedin.glu.orchestration.engine.session.SessionService

/**
 * @author yan@pongasoft.com */
/**
 * Initializes the user session, current fabric and current system (was UserPreferencesFilters)
 */
class UserPreferencesInterceptor
{
  public static final String CUSTOM_DELTA_DEFINITION_COOKIE_NAME = "ucdd"

  SystemService systemService
  FabricService fabricService
  ConsoleConfig consoleConfig
  SessionService sessionService

  // runs after AuthInterceptor
  int order = HIGHEST_PRECEDENCE + 200

  UserPreferencesInterceptor()
  {
    // static resources (src/main/webapp, served under /static) do not go through a controller:
    // no authentication needed (the login page uses them) and no hibernate session
    matchAll().excludes(uri: '/static/**')
  }

  boolean before()
  {
        // the error dispatch (ex: 404 page, which is a forward when deployed as a war, see spring
        // boot ErrorPageFilter) runs outside of the hibernate session (no open session in view)
        // and the request has already been initialized by the original dispatch
        if(!request.user ||
           request.dispatcherType == jakarta.servlet.DispatcherType.ERROR ||
           request.getAttribute(jakarta.servlet.RequestDispatcher.ERROR_STATUS_CODE) != null)
        {
          return true
        }

        // Initializes the user session
        UserSession userSession = initUserSession(params, request)

        // Initializes the fabric
        Fabric fabric = initFabric(params, request, userSession)

        // Initializes the system
        initSystemModel(fabric, userSession, params, flash, request)

        return true
  }

  boolean after()
  {
        if(request.user)
        {
          ['fabric'].each {
            ConsoleHelper.saveCookie(response, it, request[it]?.name)
          }

          // saving the name in the cookie
          if(request.userSession)
            ConsoleHelper.saveCookie(response,
                                     CUSTOM_DELTA_DEFINITION_COOKIE_NAME,
                                     request.userSession.customDeltaDefinition.name)
        }
        return true
  }

  void afterView() {}

  /**
   * look for the fabric in request and or cookies
   */
  Fabric initFabric(params, request, UserSession userSession)
  {
    // 1) request first then user session then cookie
    def fabric = params.fabric ?: (userSession?.fabric ?: ConsoleHelper.getCookieValue(request, 'fabric'))

    if(fabric)
    {
      fabric = fabricService.findFabric(fabric)
    }

    // 2) last resort (when only 1 fabric, simply select it...)
    if(!fabric && !request.isRestRequest)
    {
      def fabricNames = fabricService.listFabricNames()
      if(fabricNames.size() == 1)
      {
        fabric = fabricService.findFabric(fabricNames.iterator().next())
      }
    }

    // save the fabric in the request and in the session
    request.fabric = fabric
    if(userSession)
      userSession.fabric = fabric?.name

    return fabric
  }

  /**
   * Initializes the current system: it will be filtered automatically
   */
  SystemModel initSystemModel(Fabric fabric,
                              UserSession userSession,
                              params,
                              flash,
                              request)
  {
    if(fabric)
    {
      SystemModel system = systemService.findCurrentSystem(fabric.name)

      if(system)
      {
        system = system.clone()

        // if a systemFilter parameter is provided, use it
        String filter = params.systemFilter

        if(filter != null)
        {
          system = system.unfilter().filterBy(filter)
        }
        else
        {
          // if a custom filter is provided, use it
          system = system.filterBy(userSession?.customFilter)
        }

        // save the system in the request
        request.system = system
      }

      return system
    }
    else
    {
      return null
    }
  }

  /**
   * Initializes user session
   */
  UserSession initUserSession(params, request)
  {
    // when rest request we do not initialize the user session!
    if(request.isRestRequest)
    {
      return null
    }

    String cddName =
      ConsoleHelper.getRequestValue(params, request, CUSTOM_DELTA_DEFINITION_COOKIE_NAME)

    // do we clear the session entirely?
    if(ConsoleHelper.getOptionalBooleanParamsValue(params, 'session.clear', false))
      sessionService.clearUserSession()

    // locate user session
    UserSession userSession = sessionService.findUserSession(cddName)

    // do we reset the session?
    if(ConsoleHelper.getOptionalBooleanParamsValue(params, 'session.reset', false))
      userSession.resetCustomDeltaDefinition()

    // set custom filter
    def sessionFilter = params['session.systemFilter']
    if(sessionFilter instanceof String)
      userSession.setCustomFilter(sessionFilter)
    else
      sessionFilter?.each { userSession.setCustomFilter(it) }

    // adjust summary
    userSession.customDeltaDefinition.summary =
      ConsoleHelper.getOptionalBooleanParamsValue(params,
                                                  'session.summary',
                                                  userSession.customDeltaDefinition.summary)

    // adjust errorsOnly
    userSession.customDeltaDefinition.errorsOnly =
      ConsoleHelper.getOptionalBooleanParamsValue(params,
                                                  'session.errorsOnly',
                                                  userSession.customDeltaDefinition.errorsOnly)

    // set groupBy
    String groupBy = params['session.groupBy']
    userSession.setGroupBy(groupBy)

    // finally store the user session in the request
    request.userSession = userSession

    return userSession
  }
}
