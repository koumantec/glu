/*
 * Copyright (c) 2010-2010 LinkedIn, Inc
 * Portions Copyright (c) 2011-2015 Yan Pujante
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

spec = [
  name: 'glu',
  group: 'org.pongasoft',
  version: '6.0.0',

  versions: [
    jdk: '25',
    groovy: '6.0.0',
    grails: '8.0.0', // console (grails 8 is built on groovy 5: see MIGRATION.md / groovy-callsite)
    jetty: '12.1.15',
    restlet: '2.6.1', // first restlet version based on jetty 12 / jakarta
    slf4j: '2.0.20',
    sigar: '1.6.4',
    sphinx: '1.2b3',
    zookeeper: '3.10.0'
  ],

  // information about the build framework itself
  build: [
    type: "gradle",
    commands: [
      "snapshot": "./gradlew clean test release",
      "release": "./gradlew -Prelease=true clean test release"
    ]
  ]
]

spec.scmUrl = "git@github.com:pongasoft/${spec.name}.git"
spec.scm = 'git'

/**
 * External dependencies
 */
spec.external = [
  ant: 'org.apache.ant:ant:1.10.18',
  commonsCli: 'commons-cli:commons-cli:1.11.0',
  commonsIO: 'commons-io:commons-io:2.22.0',
  ehcacheCore: 'net.sf.ehcache:ehcache-core:2.6.11',
  grailsBom: "org.apache.grails:grails-bom:${spec.versions.grails}",
  // GORM (@Entity AST transformation + GormEntity runtime)
  gormCore: "org.apache.grails.data:grails-datamapping-core:${spec.versions.grails}",
  groovy: "org.apache.groovy:groovy:${spec.versions.groovy}",
  groovyAnt: "org.apache.groovy:groovy-ant:${spec.versions.groovy}",
  // groovy 6 moved the legacy (non indy) call sites in a separate module: required by any library
  // compiled for groovy <= 5 in non indy mode (grails 8 !)
  groovyCallsite: "org.apache.groovy:groovy-callsite:${spec.versions.groovy}",
  groovyCli: "org.apache.groovy:groovy-cli-commons:${spec.versions.groovy}",
  groovyJson: "org.apache.groovy:groovy-json:${spec.versions.groovy}",
  groovyTemplates: "org.apache.groovy:groovy-templates:${spec.versions.groovy}",
  groovyTest: "org.apache.groovy:groovy-test:${spec.versions.groovy}",
  groovyXml: "org.apache.groovy:groovy-xml:${spec.versions.groovy}",
  hsqldb: 'org.hsqldb:hsqldb:2.7.4',
  ivy: 'org.apache.ivy:ivy:2.5.3',
  jbcrypt: 'org.mindrot:jbcrypt:0.4', // only to verify legacy (glu 5.x) password hashes
  bouncyCastle: 'org.bouncycastle:bcprov-jdk18on:1.87', // argon2id password hashing
  jacksonCore: 'com.fasterxml.jackson.core:jackson-core:2.22.4',
  jacksonDatabind: 'com.fasterxml.jackson.core:jackson-databind:2.22.4',
  json: 'org.json:json:20260814',
  jakartaServletApi: 'jakarta.servlet:jakarta.servlet-api:6.1.0',
  jettyHomePackage: [
    group: "org.eclipse.jetty",
    name: "jetty-home",
    version: spec.versions.jetty,
    ext: "tar.gz"
  ],
  junit: 'junit:junit:4.13.2',
  log4j: 'ch.qos.reload4j:reload4j:1.2.27', // drop-in (and maintained) replacement for log4j 1.2.17
  mimeUtil: 'eu.medsea.mimeutil:mime-util:2.1.3',
  restlet: "org.restlet:org.restlet:${spec.versions.restlet}",
  restletExtJson: "org.restlet:org.restlet.ext.json:${spec.versions.restlet}",
  restletExtJetty: "org.restlet:org.restlet.ext.jetty:${spec.versions.restlet}",
  // console security (jakarta)
  shiroCore: 'org.apache.shiro:shiro-core:3.0.2',
  shiroWeb: 'org.apache.shiro:shiro-web:3.0.2',
  sigar: "com.hyperic:sigar:${spec.versions.sigar}",
  // zookeeper 3.10 references snappy (scope provided in its pom) when writing snapshots
  snappy: 'org.xerial.snappy:snappy-java:1.1.10.12',
  // zookeeper 3.10 server metrics (scope provided in its pom), same version as zookeeper's own distribution
  dropwizardMetrics: 'io.dropwizard.metrics:metrics-core:4.1.12.1',
  slf4j: "org.slf4j:slf4j-api:${spec.versions.slf4j}",
  slf4jLog4j: "org.slf4j:slf4j-reload4j:${spec.versions.slf4j}",
  slf4jJul: "org.slf4j:jul-to-slf4j:${spec.versions.slf4j}",
  zookeeper: "org.apache.zookeeper:zookeeper:${spec.versions.zookeeper}"
]

/**
 * Internal (vendored) libraries: utils-misc and utils-zookeeper are no longer published anywhere
 * (bintray/jcenter are gone) and needed to be recompiled for groovy 6 / zookeeper 3.10 so they
 * now live in this repository (under libs/)
 */
spec.internal = [
  utilsMiscCore: ':libs:utils-misc:org.linkedin.util-core',
  utilsMiscGroovy: ':libs:utils-misc:org.linkedin.util-groovy',
  utilsZookeeperImpl: ':libs:utils-zookeeper:org.linkedin.zookeeper-impl',
  utilsZookeeperCliImpl: ':libs:utils-zookeeper:org.linkedin.zookeeper-cli-impl',
  utilsZookeeperServer: ':libs:utils-zookeeper:org.linkedin.zookeeper-server',
  utilsZookeeperCli: ':libs:utils-zookeeper:org.linkedin.zookeeper-cli',
]

