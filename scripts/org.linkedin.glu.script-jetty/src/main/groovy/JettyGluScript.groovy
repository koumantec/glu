/*
 * Copyright (c) 2011 Yan Pujante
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

import org.linkedin.glu.agent.api.ShellExecException

/**
 * The purpose of this glu script is to deploy (in an atomic fashion), a jetty container and some
 * webapps. This glu script is extensively commented in order to serve as good documentation on
 * how to write a glu script.
 *
 * <p>
 * This glu script has been tested with jetty 12.1 (<code>jetty-home</code> distribution). It uses
 * the jetty 12 'home/base' layout: the distribution is installed (untouched) under
 * <code>mountPoint/jetty-home</code> and the configuration/webapps live under
 * <code>mountPoint/jetty-base</code>. Webapps are deployed in the <code>ee10</code> (jakarta
 * servlet 6) environment.
 *
 * <p>
 * This glu script uses the following <code>initParameters</code>:
 * <ul>
 * <li>
 * skeleton: a url pointing to where the tar ball for jetty is located. Required.
 * Example: https://repo1.maven.org/maven2/org/eclipse/jetty/jetty-home/12.1.15/jetty-home-12.1.15.tar.gz
 * Note that in production, you should not point to this distribution directly but instead point to a local repo.
 * </li>
 * <li>
 * port: which port should jetty run on. Optional (default to 8080)
 * </li>
 * <li>
 * webapps: an array of webapps entries with each entry being a map:
 * <pre>
 *    contextPath: "/cp1" // where to 'mount' the webapp in jetty (required)
 *    war: a url pointing to the war (similar to skeleton value) (required)
 *    monitor: "/monitor" // a path (relative to contextPath!) for monitoring (optional)
 * </pre>
 * </li>
 * <li>
 * serverMonitorFrequency: how often to run the monitor. Optional (default to 15s)
 * </li>
 * <li>
 * startTimeout: how long to wait for declaring the server up. Optional (default to
 * <code>null</code> which means forever). Note that 'forever' is usually the right value
 * as you can always interrupt an action if it takes an abnormal long time to execute.
 * </li>
 * <li>
 * stopTimeout: how long to wait for declaring the server down. Optional (default to
 * <code>null</code> which means forever). Note that 'forever' is usually the right value
 * as you can always interrupt an action if it takes an abnormal long time to execute.
 * </li>
 * </ul>
 *
 * <p>Here is an example of system representing those values (json format)
 * <pre>
 * "initParameters": {
 *  "port": 9000,
 *  "skeleton": "http://localhost:8080/glu/repository/tgzs/jetty-home-12.1.15.tar.gz",
 *  "webapps": [
 *    {
 *      "contextPath": "/cp1",
 *      "monitor": "/monitor",
 *      "war": "http://localhost:8080/glu/repository/wars/org.linkedin.glu.samples.sample-webapp-1.6.0-SNAPSHOT.war"
 *    },
 *    {
 *      "contextPath": "/cp2",
 *      "monitor": "/monitor",
 *      "war": "http://localhost:8080/glu/repository/wars/org.linkedin.glu.samples.sample-webapp-1.6.0-SNAPSHOT.war"
 *    }
 *  ]
 *}
 * </pre>
 */
class JettyGluScript
{
  // this is how you express a dependency on a given agent version (it is a min requirement, meaning
  // if the agent is at least v1.6.0 then this glu script can run in it
  static requires = {
    agent(version: '1.6.0')
  }

  /*******************************************************
   * Script state
   *******************************************************/

  // the following fields represent the state of the script and will be exported to ZooKeeper
  // automatically thus will be available in the console or any other program 'listening' to
  // ZooKeeper

  // this @script.version@ is replaced at build time
  def version = '@script.version@'
  def serverRoot
  def jettyHome
  def jettyBase
  def serverCmd
  def logsDir
  def serverLog
  def gcLog
  def pid
  def pids
  def port
  def webapps

  /*******************************************************
   * install phase
   *******************************************************/

  // * log, shell and mountPoint are 3 'variables' available in any glu script
  // * note how we use 'mountPoint' for the jetty installation. It is done this way because the
  // agent automatically cleans up whatever goes in mountPoint on uninstall. Also mountPoint is
  // guaranteed to be unique so it is a natural location to install the software which allows
  // to install more than one instance of it on a given machine/agent.
  // * every file system call (going through shell.xx methods) is always relative to wherever
  // the agent apps folder was configured

  def install = {
    log.info "Installing..."

    // fetching/installing jetty
    def jettySkeleton = shell.fetch(params.skeleton)
    def distribution = shell.untar(jettySkeleton)
    shell.rmdirs(mountPoint)
    serverRoot = shell.mkdirs(mountPoint)

    // jetty 12: JETTY_HOME (the distribution, never modified) / JETTY_BASE (the instance)
    jettyHome = shell.mv(shell.ls(distribution)[0], serverRoot.'jetty-home')
    jettyBase = shell.mkdirs(serverRoot.'jetty-base')
    shell.mkdirs(jettyBase.'start.d')
    shell.mkdirs(jettyBase.'webapps')
    shell.mkdirs(jettyBase.'wars')

    // assigning variables
    logsDir = shell.mkdirs(jettyBase.'logs')
    serverLog = logsDir.'jetty-start.log'
    gcLog = logsDir.'gc.log'

    // make sure all bin/*.sh files are executable
    shell.ls(jettyHome.bin) {
      include(name: '*.sh')
    }.each { shell.chmodPlusX(it) }

    log.info "Install complete."
  }

  /*******************************************************
   * configure phase
   *******************************************************/

  // in this phase we set up a timer which will monitor the server. The reason why it is setup
  // in the configure phase rather than the start phase is because this way we can both detect
  // when the server goes down and up! (for example if you kill it on the command line and
  // restart it without going through glu, the monitor will detect it)

  def configure = {
    log.info "Configuring..."

    // first we configure the server
    configureServer()

    // second we configure the apps
    configureWebapps()

    // setting up a timer to monitor the server
    timers.schedule(timer: serverMonitor,
                    repeatFrequency: params.serverMonitorFrequency ?: '15s')

    log.info "Configuration complete."
  }

  /*******************************************************
   * start phase
   *******************************************************/
  def start = {
    log.info "Starting..."

    shell.exec("${serverCmd} start > /dev/null 2>&1 &")

    // we wait for the process to be started (should be quick... but jetty 12 start.jar resolves
    // the modules before forking the server jvm)
    shell.waitFor(timeout: '30s', heartbeat: '250') {
      doSetPid(isProcessUp())
    }

    // now that the process should be up, we wait for the server to be up
    // when jetty starts, it also starts all the contexts and only then start listening on
    // the port... this will effectively wait for all the apps to be up!
    shell.waitFor(timeout: params.startTimeout, heartbeat: '1s') { duration ->
      log.info "${duration}: Waiting for server to be up"

      // we check if the server is down already... in which case we throw an exception
      if(isProcessDown())
        shell.fail("Server could not start. Check the log file for errors.")

      return isServerUp()
    }

    if(checkWebapps() == 'dead')
    {
      shell.fail("Webapps did not deploy properly, server has been shutdown. Check the log file for errors.")
    }
    else
    {
      log.info "Started jetty on port ${port}."
    }
  }

  /*******************************************************
   * stop phase
   *******************************************************/
  def stop = { args ->
    log.info "Stopping..."

    doStop()

    log.info "Stopped."
  }

  /*******************************************************
   * unconfigure phase
   *******************************************************/

  // we remove the timer set in the configure phase

  def unconfigure = {
    log.info "Unconfiguring..."

    timers.cancel(timer: serverMonitor)

    port = null

    log.info "Unconfiguration complete."
  }

  /*******************************************************
   * uninstall phase
   *******************************************************/

  // note that since it does nothing, it can simply be removed. It is there just to enforce the
  // fact that it really does nothing. Indeed the agent will automatically clean up after this
  // phase and delete whatever was installed under 'mountPoint'

  def uninstall = {
    // nothing
  }

  // a closure called by the rest of the code but not by the agent directly
  private def doStop = {
    if(isProcessDown())
    {
      log.info "Server already down."
    }
    else
    {
      // invoke the stop command
      shell.exec("${serverCmd} stop")

      // we wait for the process to be stopped
      shell.waitFor(timeout: params.stopTimeout, heartbeat: '1s') { duration ->
        log.info "${duration}: Waiting for server to be down"
        isProcessDown()
      }
    }

    doSetPid(null)
  }

  // a method called by the rest of the code but not by the agent directly

  // why use closure vs method ? the rule is simple: if you are modifying any field (the ones
  // defined at the top of this file), then use a closure otherwise the update won't make it to
  // ZooKeeper.

  private Integer isProcessUp()
  {
    try
    {
      def output = shell.exec("${serverCmd} check")
      def matcher = output =~ /Jetty running pid=([0-9]+)/
      if(matcher)
        return matcher[0][1] as int
      else
        return null
    }
    catch(ShellExecException e)
    {
      return null
    }
  }

  private Integer isServerUp()
  {
    Integer newPid = isProcessUp()
    if(newPid && shell.listening('localhost', port))
      return newPid
    else
      return null
  }

  private boolean isProcessDown()
  {
    isProcessUp() == null
  }

  private def configureServer = {
    port = (params.port ?: 8080) as int

    shell.saveContent(jettyBase.'start.d/glu.ini', DEFAULT_JETTY_CONFIG, ['jetty.port': port])

    // -Xloggc / -XX:+PrintGCDateStamps were removed in jdk 9+ => unified logging
    // (jetty 12 jetty.sh requires a value for every system property)
    String javaOptions = "-Xlog:gc*:file=${gcLog.file}:time -Dcom.sun.management.jmxremote=true"

    serverCmd = shell.saveContent(serverRoot.'bin/jetty-ctl.sh',
                                  DEFAULT_JETTY_CTL, [
                                  'java.options': javaOptions,
                                  'jetty.home': jettyHome.file,
                                  'jetty.base': jettyBase.file,
                                  'jetty.run': logsDir.file,
                                  'jetty.sh': jettyHome.'bin/jetty.sh'.file
                                  ])

    shell.chmodPlusX(serverCmd)
  }

  private def configureWebapps = {
    def w = params.webapps ?: []

    // case when only one webapp provided as a map
    if(w instanceof Map)
      w = [w]

    def ws = [:]

    w.each {
      def webapp = configureWebapp(it)
      if(ws.containsKey(webapp.contextPath))
        shell.fail("deplicate contextPath ${webapp.contextPath}")
      ws[webapp.contextPath] = webapp
    }

    webapps = ws
  }

  private def configureWebapp = { webapp ->
    if(webapp.war)
      configureWar(webapp)
    else
    {
      if(webapp.resources)
        configureResources(webapp)
      else
        shell.fail("cannot configure webapp: ${webapp}")
    }
  }

  private def configureWar = { webapp ->
    String contextPath = (webapp.contextPath ?: '/').toString()
    String name = contextPath.replace('/', '_')

    def war = shell.fetch(webapp.war, jettyBase."wars/${name}.war")

    def context = shell.saveContent(jettyBase."webapps/${name}.xml",
                                    WAR_CONTEXT,
                                    ['war.localWar': war.file.canonicalPath,
                                    'war.contextPath': contextPath])

    return [
      remoteWar: webapp.war,
      localWar: war,
      contextPath: contextPath,
      context: context,
      monitor: webapp.monitor
    ]
  }

  private def configureResources = { webapp ->
    // TODO MED YP: add configuration for resource only wars
  }

  /**
   * @return a map of failed apps. The map is empty if there is none. The key is the context path
   * and the value can be 'busy', 'dead' or 'unknown' if in the process of being deployed
   */
  private Map<String, String> getFailedWebapps()
  {
    Map<String, String> failedWebapps = [:]

    // when no webapps at all there is no need to talk to the server
    if(!webapps)
      return failedWebapps

    webapps.keySet().each { String contextPath ->
      def monitor = webapps[contextPath]?.monitor
      if(monitor)
      {
        try
        {
          def head = shell.httpHead("http://localhost:${port}${contextPath}${monitor}")

          switch(head.responseCode)
          {
            case 200:
              failedWebapps.remove(contextPath)
              break

            case 503:
              if(getMonitorState(head) == 'BUSY')
                failedWebapps[contextPath] = 'busy'
              else
                failedWebapps[contextPath] = 'dead'
              break

            default:
              log.warn "Unexpected response code: ${head.responseCode} for ${contextPath}"
              failedWebapps[contextPath] = 'dead'
          }
        }
        catch(IOException e)
        {
          log.debug("Could not talk to ${contextPath}", e)
          failedWebapps[contextPath] = 'dead'
        }
      }
    }

    return failedWebapps
  }

  /**
   * Jetty 12 (servlet 6) does not send custom HTTP reason phrases anymore, so the state of the
   * webapp is read from the <code>X-glu-monitoring</code> header (format: <code>STATE [description]</code>)
   * and only falls back on the reason phrase.
   */
  static String getMonitorState(Map head)
  {
    def header = head.headers?.find { k, v -> k?.equalsIgnoreCase('X-glu-monitoring') }?.value
    if(header)
      return header[0].toString().tokenize(' ')[0]
    return head.responseMessage
  }

  /**
   * @return 'ok' if all apps are good, 'dead' if any app is dead, 'busy' if any app is busy,
   *         otherwise 'unknown' (which is when the apps are in the process of being deployed)
   */
  private String checkWebapps()
  {
    def failedApps = getFailedWebapps()

    if(failedApps.isEmpty())
      return 'ok'

    if(failedApps.values().find { it == 'dead' })
    {
      log.warn ("Failed apps: ${failedApps}. Shutting down server...")
      doStop()
      return 'dead'
    }
    else
    {
      if(failedApps.values().find { it == 'busy'} )
        return 'busy'
    }

    return 'unknown'
  }

  /**
   * Check that both server and webapps are up
   */
  private def checkServerAndWebapps = {
    def up = [server: false, webapps: 'unknown']

    doSetPid(isServerUp())
    up.server = pid != null
    if(up.server)
      up.webapps = checkWebapps()

    return up
  }

  /**
   * Defines the timer that will check for the server to be up and running and will act
   * according if not (change state)
   */
  def serverMonitor = {
    try
    {
      def up = checkServerAndWebapps()

      def currentState = stateManager.state.currentState
      def currentError = stateManager.state.error

      def newState = null
      def newError = null

      // case when current state is running
      if(currentState == 'running')
      {
        if(!up.server || up.webapps == 'dead')
        {
          newState = 'stopped'
          doSetPid(null)
          newError = 'Server down detected. Check the log file for errors.'
          log.warn "${newError} => forcing new state ${newState}"
        }
        else
        {
          if(up.webapps == 'busy')
          {
            newError = 'Server is up but some webapps are busy. Check the log file for errors.'
            if(newError != currentError)
            {
              newState = 'running' // remain running but set in error
              log.warn newError
            }
          }
          else
          {
            if(up.webapps == 'ok' && currentError)
            {
              newState = 'running' // remain running
              log.info "All webapps are up, clearing error status."
            }
          }
        }
      }
      else
      {
        if(up.server && up.webapps == 'ok')
        {
          newState = 'running'
          log.info "Server up detected."
        }
      }

      if(newState)
        stateManager.forceChangeState(newState, newError)

      log.debug "Server Monitor: ${stateManager.state.currentState} / ${up}"
    }
    catch(Throwable th)
    {
      log.warn "Exception while running serverMonitor: ${th.message}"
      log.debug("Exception while running serverMonitor (ignored)", th)
    }
  }

  private Closure<Integer> doSetPid = { Integer newPid ->
    if(newPid)
    {
      pid = newPid
      // in order for groovy/glu to detect the changes inside the map, the entire map should be
      // recreated every time (simply treat it as an immutable map...)
      pids = [
        (newPid): [
          'org.linkedin.app.name': "Jetty container [${port}]"
        ]
      ]
    }
    else
    {
      pid = null
      pids = null
    }

    return newPid
  }

  static String DEFAULT_JETTY_CTL = """#!/bin/bash
JAVA_OPTIONS="@java.options@" JETTY_HOME="@jetty.home@" JETTY_BASE="@jetty.base@" JETTY_RUN="@jetty.run@" @jetty.sh@ "\$@"
"""

  // jetty 12 modules enabled in the jetty base (ee10 = jakarta servlet 6)
  // note: the property must come first, otherwise it would only apply to the ee10 environment
  static String DEFAULT_JETTY_CONFIG = """jetty.http.port=@jetty.port@
--module=server
--module=http
--module=jmx
--module=ee10-deploy
--module=ee10-jsp
"""

  static String WAR_CONTEXT = """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE Configure PUBLIC "-//Jetty//Configure//EN" "https://jetty.org/configure_10_0.dtd">
<Configure class="org.eclipse.jetty.ee10.webapp.WebAppContext">
  <Set name="contextPath">@war.contextPath@</Set>
  <Set name="war">@war.localWar@</Set>
</Configure>
"""
}