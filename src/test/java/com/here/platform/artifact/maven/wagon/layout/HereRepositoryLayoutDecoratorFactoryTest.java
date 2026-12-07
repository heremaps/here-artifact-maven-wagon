/*
 * Copyright (C) 2018-2026 HERE Europe B.V.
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
 * SPDX-License-Identifier: Apache-2.0
 * License-Filename: LICENSE
 */
package com.here.platform.artifact.maven.wagon.layout;

import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.repository.RepositoryPolicy;
import org.eclipse.aether.spi.connector.checksum.ChecksumAlgorithmFactory;
import org.eclipse.aether.spi.connector.layout.RepositoryLayout;
import org.eclipse.aether.spi.connector.layout.RepositoryLayoutFactory;
import org.eclipse.aether.transfer.NoRepositoryLayoutException;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class HereRepositoryLayoutDecoratorFactoryTest {

  private HereRepositoryLayoutFactory factory;
  private RepositoryLayoutFactory mavenLayoutFactory;
  private RepositoryLayout mavenLayout;
  private RepositorySystemSession repositorySystemSession;

  @Before
  public void setup() throws NoRepositoryLayoutException {
    mavenLayoutFactory = mock(RepositoryLayoutFactory.class);
    mavenLayout = mock(RepositoryLayout.class);
    when(mavenLayout.getChecksumAlgorithmFactories())
        .thenReturn(Collections.singletonList(mock(ChecksumAlgorithmFactory.class)));
    repositorySystemSession = mock(RepositorySystemSession.class);
    when(mavenLayoutFactory.newInstance(eq(repositorySystemSession), any(RemoteRepository.class)))
        .thenReturn(mavenLayout);
    factory = new HereRepositoryLayoutFactory(mavenLayoutFactory);
  }

  @Test
  public void testCreateDefaultLayout() throws NoRepositoryLayoutException {
    RemoteRepository repository = repository("https://example.com", "default");
    assertSame(mavenLayout, factory.newInstance(repositorySystemSession, repository));
    verify(mavenLayoutFactory).newInstance(repositorySystemSession, repository);
  }

  @Test
  public void testCreateDefaultLayoutHereUrl() throws NoRepositoryLayoutException {
    assertHereLayout(repository("here+https://example.com", "default"));
  }

  @Test
  public void testCreateHereLayout() throws NoRepositoryLayoutException {
    assertHereLayout(repository("https://example.com", "here"));
  }

  @Test
  public void testCreateHereLayoutIgnoresCase() throws NoRepositoryLayoutException {
    assertHereLayout(repository("https://example.com", "HeRe"));
  }

  @Test
  public void testUnsupportedLayoutIsDelegated() throws NoRepositoryLayoutException {
    RemoteRepository repository = repository("https://example.com", "unsupported");
    NoRepositoryLayoutException failure = new NoRepositoryLayoutException(repository);
    when(mavenLayoutFactory.newInstance(repositorySystemSession, repository)).thenThrow(failure);
    assertSame(failure, assertThrows(NoRepositoryLayoutException.class,
        () -> factory.newInstance(repositorySystemSession, repository)));
  }

  private void assertHereLayout(RemoteRepository repository) throws NoRepositoryLayoutException {
    String originalContentType = repository.getContentType();
    RepositoryLayout layout = factory.newInstance(repositorySystemSession, repository);
    assertEquals("com.example/test-schema/1.0/test-schema-1.0.jar",
        layout.getLocation(new DefaultArtifact("com.example:test-schema:jar:1.0"), false).getPath());

    ArgumentCaptor<RemoteRepository> captor = ArgumentCaptor.forClass(RemoteRepository.class);
    verify(mavenLayoutFactory).newInstance(eq(repositorySystemSession), captor.capture());
    RemoteRepository delegatedRepository = captor.getValue();
    assertEquals("default", delegatedRepository.getContentType());
    assertEquals(repository.getId(), delegatedRepository.getId());
    assertEquals(repository.getUrl(), delegatedRepository.getUrl());
    assertEquals(repository.getPolicy(false), delegatedRepository.getPolicy(false));
    assertEquals(repository.getPolicy(true), delegatedRepository.getPolicy(true));
    assertEquals(originalContentType, repository.getContentType());

    // Checksum behavior must still come from Maven's injected layout.
    assertSame(mavenLayout.getChecksumAlgorithmFactories(), layout.getChecksumAlgorithmFactories());
  }

  private RemoteRepository repository(String url, String layout) {
    return new RemoteRepository.Builder("test", layout, url)
        .setReleasePolicy(new RepositoryPolicy(true, RepositoryPolicy.UPDATE_POLICY_NEVER,
            RepositoryPolicy.CHECKSUM_POLICY_FAIL))
        .build();
  }
}
