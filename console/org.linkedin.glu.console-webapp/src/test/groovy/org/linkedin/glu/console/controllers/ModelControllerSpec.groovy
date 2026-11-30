/*
 * Copyright (c) 2011-2015 Yan Pujante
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

package org.linkedin.glu.console.controllers

import spock.lang.Specification
import static org.junit.Assert.*
import grails.testing.web.controllers.ControllerUnitTest

import org.linkedin.glu.orchestration.engine.system.CurrentSystemModelDetails
import org.linkedin.glu.orchestration.engine.system.SystemService
import org.linkedin.glu.provisioner.core.model.SystemModel
import org.linkedin.util.clock.SystemClock

import jakarta.servlet.http.HttpServletResponse
import groovy.mock.interceptor.MockFor
import org.linkedin.glu.orchestration.engine.agents.AgentsService
import org.linkedin.glu.provisioner.core.model.JsonSystemModelRenderer

/**
 * @author yan@pongasoft.com */
class ModelControllerSpec extends Specification implements ControllerUnitTest<ModelController>
{
  def renderer = new JsonSystemModelRenderer()

  def setup()
  {
    controller.systemModelRenderer = renderer
  }

  private void do_testGetStaticModelWithETag1()
  {
    SystemModel systemModel = new SystemModel()
    systemModel.metadata.p1 = 'v1'
    systemModel.fabric = 'f1'

    long now = 1000000;

    def details = [
      dateCreated: new Date(now - 10),
      createdBy: 'creator',
      fabric: 'f1',
      lastUpdated: new Date(now),
      lastUpdatedBy: 'updater'
    ]

    withSystemService(systemModel, details) {
      // test with no etag => returns the model
      controller.request.system = systemModel
      controller.request.fabric = [name: 'f1']
      controller.request['jakarta.servlet.forward.query_string'] = "prettyPrint=true"
      controller.params.prettyPrint = true
      controller.rest_get_static_model()

      assertEquals(renderer.prettyPrint(systemModel), controller.response.contentAsString)
      assertEquals("creator", controller.response.getHeader('X-glu-createdBy'))
      assertEquals("updater", controller.response.getHeader('X-glu-setAsCurrentBy'))
      assertEquals(now - 10 as String, controller.response.getHeader('X-glu-timeCreated'))
      assertEquals(now as String, controller.response.getHeader('X-glu-timeSetAsCurrent'))
      assertEquals("c52eaf03914186be78b516088b7f77d5cea512225c4d178157ed3f1b9553ec03", controller.response.getHeader('ETag'))
    }
  }

  private void do_testGetStaticModelWithETag2()
  {
    SystemModel systemModel = new SystemModel()
    systemModel.metadata.p1 = 'v1'
    systemModel.fabric = 'f1'

    long now = 1000000;

    def details = [
      dateCreated: new Date(now - 10),
      createdBy: 'creator',
      fabric: 'f1',
      lastUpdated: new Date(now),
      lastUpdatedBy: 'updater'
    ]

    withSystemService(systemModel, details) {
      // test with no etag => returns the model
      controller.request.system = systemModel
      controller.request.fabric = [name: 'f1']
      controller.request['jakarta.servlet.forward.query_string'] = "prettyPrint=true"
      controller.params.prettyPrint = true
      controller.request.addHeader('If-None-Match', "c52eaf03914186be78b516088b7f77d5cea512225c4d178157ed3f1b9553ec03")
      controller.rest_get_static_model()

      assertEquals(HttpServletResponse.SC_NOT_MODIFIED, controller.response.status)
    }
  }


  private void do_testGetStaticModelWithETag3()
  {
    SystemModel systemModel = new SystemModel()
    systemModel.metadata.p1 = 'v1'
    systemModel.metadata.p2 = 'v2'

    long now = 1000000;

    def details = [
      dateCreated: new Date(now - 10),
      createdBy: 'creator',
      fabric: 'f1',
      lastUpdated: new Date(now),
      lastUpdatedBy: 'updater'
    ]

    withSystemService(systemModel, details) {
    // model is different => should return new version with new etag
      controller.request.system = systemModel
      controller.request.fabric = [name: 'f1']
      controller.request['jakarta.servlet.forward.query_string'] = "prettyPrint=true"
      controller.params.prettyPrint = true
      controller.request.addHeader('If-None-Match', "c52eaf03914186be78b516088b7f77d5cea512225c4d178157ed3f1b9553ec03")
      controller.rest_get_static_model()

      assertEquals(renderer.prettyPrint(systemModel), controller.response.contentAsString)
      assertEquals("creator", controller.response.getHeader('X-glu-createdBy'))
      assertEquals("updater", controller.response.getHeader('X-glu-setAsCurrentBy'))
      assertEquals(now - 10 as String, controller.response.getHeader('X-glu-timeCreated'))
      assertEquals(now as String, controller.response.getHeader('X-glu-timeSetAsCurrent'))
      assertEquals("4fc385fb4544d0dfa922fc61abb03044339ca7808f4207bd624efd4a9cf5e6e8", controller.response.getHeader('ETag'))
    }
  }

  private void do_testGetStaticModelWithETag4()
  {
    SystemModel systemModel = new SystemModel()
    systemModel.metadata.p1 = 'v1'

    long now = 1000000;

    def details = [
      dateCreated: new Date(now - 10),
      createdBy: 'creator',
      fabric: 'f1',
      lastUpdated: new Date(now),
      lastUpdatedBy: 'updater'
    ]

    withSystemService(systemModel, details) {
      // query string is different => should return new version with new etag
      controller.request.system = systemModel
      controller.request.fabric = [name: 'f1']
      controller.request['jakarta.servlet.forward.query_string'] = "prettyPrint=true&legacy=true"
      controller.params.prettyPrint = true
      controller.request.addHeader('If-None-Match', "c52eaf03914186be78b516088b7f77d5cea512225c4d178157ed3f1b9553ec03")
      controller.rest_get_static_model()

      assertEquals(renderer.prettyPrint(systemModel), controller.response.contentAsString)
      assertEquals("creator", controller.response.getHeader('X-glu-createdBy'))
      assertEquals("updater", controller.response.getHeader('X-glu-setAsCurrentBy'))
      assertEquals(now - 10 as String, controller.response.getHeader('X-glu-timeCreated'))
      assertEquals(now as String, controller.response.getHeader('X-glu-timeSetAsCurrent'))
      assertEquals("c655d0dda5440c4d666e2c775fdbc620fba09716ac1542be88a184918ba504e6", controller.response.getHeader('ETag'))
    }
  }

  private void do_testGetLiveModelWithETag1()
  {
    SystemModel systemModel = new SystemModel()
    systemModel.metadata.p1 = 'v1'

    withAgentsService(systemModel) {
      // test with no etag => returns the model
      controller.request.system = systemModel
      controller.request['jakarta.servlet.forward.query_string'] = "prettyPrint=true"
      controller.params.prettyPrint = true
      controller.rest_get_live_model()

      assertEquals(renderer.prettyPrint(systemModel), controller.response.contentAsString)
      assertEquals("5fcff64f6c83d9970591579ecb047e5adf48c9fe5fcc1e337b21b3430980dbb6", controller.response.getHeader('ETag'))
    }
  }

  private void do_testGetLiveModelWithETag2()
  {
    SystemModel systemModel = new SystemModel()
    systemModel.metadata.p1 = 'v1'

    withAgentsService(systemModel) {
      // when providing If-None-Match => should get 304
      controller.request.system = systemModel
      controller.request['jakarta.servlet.forward.query_string'] = "prettyPrint=true"
      controller.params.prettyPrint = true
      controller.request.addHeader('If-None-Match', "5fcff64f6c83d9970591579ecb047e5adf48c9fe5fcc1e337b21b3430980dbb6")
      controller.rest_get_live_model()

      assertEquals(HttpServletResponse.SC_NOT_MODIFIED, controller.response.status)
    }
  }

  private void do_testGetLiveModelWithETag3()
  {
    SystemModel systemModel = new SystemModel()
    systemModel.metadata.p1 = 'v1'
    systemModel.metadata.p2 = 'v2'

    withAgentsService(systemModel) {
      // model is different => should return new version with new etag
      controller.request.system = systemModel
      controller.request['jakarta.servlet.forward.query_string'] = "prettyPrint=true"
      controller.params.prettyPrint = true
      controller.request.addHeader('If-None-Match', "5fcff64f6c83d9970591579ecb047e5adf48c9fe5fcc1e337b21b3430980dbb6")
      controller.rest_get_live_model()

      assertEquals(renderer.prettyPrint(systemModel), controller.response.contentAsString)
      assertEquals("82d91bf84376fc194b04dcf8b71cd154398a6091850181ed2a19f6d7616820c8", controller.response.getHeader('ETag'))
    }
  }

  private void do_testGetLiveModelWithETag4()
  {
    SystemModel systemModel = new SystemModel()
    systemModel.metadata.p1 = 'v1'

    withAgentsService(systemModel) {
      // query string is different => should return new version with new etag
      controller.request.system = systemModel
      controller.request['jakarta.servlet.forward.query_string'] = "prettyPrint=true&legacy=true"
      controller.params.prettyPrint = true
      controller.params.legacy = true
      controller.request.addHeader('If-None-Match', "5fcff64f6c83d9970591579ecb047e5adf48c9fe5fcc1e337b21b3430980dbb6")
      controller.rest_get_live_model()

      assertEquals(renderer.prettyPrint(systemModel), controller.response.contentAsString)
      assertEquals("035d3ce000e083b16ece002cea3b26b45fbea29b58297e3a6ddee73ebd606406", controller.response.getHeader('ETag'))
    }
  }

  private void withAgentsService(SystemModel systemModel, Closure closure)
  {
    def agentsServiceMock = new MockFor(AgentsService)
    agentsServiceMock.demand.getCurrentSystemModel { return systemModel }
    def agentsService = agentsServiceMock.proxyInstance()
    controller.agentsService = agentsService

    closure()

    agentsServiceMock.verify(agentsService)
  }

  private void withSystemService(SystemModel systemModel, def details, Closure closure)
  {
    def systemServiceMock = new MockFor(SystemService)
    CurrentSystemModelDetails systemModelDetails =
      new CurrentSystemModelDetails(*:details,
                                    systemModel: systemModel)
    systemServiceMock.demand.findCurrentSystemDetails { return systemModelDetails }
    def systemService = systemServiceMock.proxyInstance()
    controller.systemService = systemService

    closure()

    systemServiceMock.verify(systemService)
  }

  void "testGetStaticModelWithETag1"()
  {
    when:
    do_testGetStaticModelWithETag1()

    then:
    noExceptionThrown()
  }

  void "testGetStaticModelWithETag2"()
  {
    when:
    do_testGetStaticModelWithETag2()

    then:
    noExceptionThrown()
  }

  void "testGetStaticModelWithETag3"()
  {
    when:
    do_testGetStaticModelWithETag3()

    then:
    noExceptionThrown()
  }

  void "testGetStaticModelWithETag4"()
  {
    when:
    do_testGetStaticModelWithETag4()

    then:
    noExceptionThrown()
  }

  void "testGetLiveModelWithETag1"()
  {
    when:
    do_testGetLiveModelWithETag1()

    then:
    noExceptionThrown()
  }

  void "testGetLiveModelWithETag2"()
  {
    when:
    do_testGetLiveModelWithETag2()

    then:
    noExceptionThrown()
  }

  void "testGetLiveModelWithETag3"()
  {
    when:
    do_testGetLiveModelWithETag3()

    then:
    noExceptionThrown()
  }

  void "testGetLiveModelWithETag4"()
  {
    when:
    do_testGetLiveModelWithETag4()

    then:
    noExceptionThrown()
  }
}
