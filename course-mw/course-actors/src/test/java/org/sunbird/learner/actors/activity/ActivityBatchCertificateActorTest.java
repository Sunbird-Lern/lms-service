package org.sunbird.learner.actors.activity;

import static org.powermock.api.mockito.PowerMockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.sunbird.application.test.SunbirdApplicationActorTest;
import org.sunbird.builder.mocker.CassandraMocker;
import org.sunbird.builder.mocker.MockerBuilder;
import org.sunbird.common.exception.ProjectCommonException;
import org.sunbird.common.models.response.Response;
import org.sunbird.common.models.util.JsonKey;
import org.sunbird.common.request.Request;
import org.sunbird.common.responsecode.ResponseCode;
import org.sunbird.helper.ServiceFactory;

@RunWith(PowerMockRunner.class)
@PrepareForTest({ServiceFactory.class})
@PowerMockIgnore({
  "javax.management.*",
  "javax.net.ssl.*",
  "javax.security.*",
  "jdk.internal.reflect.*",
  "sun.security.ssl.*",
  "javax.crypto.*",
  "com.sun.org.apache.xerces.*",
  "javax.xml.*",
  "org.xml.*"
})
public class ActivityBatchCertificateActorTest extends SunbirdApplicationActorTest {

  private static final String ACTIVITY_ID = "activityId";
  private static final String BATCH_ID = "batchId";
  private static final String TEMPLATE_ID = "templateId";

  private MockerBuilder.MockersGroup group;

  public ActivityBatchCertificateActorTest() {
    init(ActivityBatchCertificateActor.class);
  }

  @Before
  public void setUp() {
    group = MockerBuilder.getFreshMockerGroup().withCassandraMock(new CassandraMocker());
    Map<String, Object> row = new HashMap<>();
    row.put(JsonKey.BATCH_ID, BATCH_ID);
    row.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    Response read = new Response();
    read.put(JsonKey.RESPONSE, new ArrayList<>(Arrays.asList(row)));
    when(group.getCassandraMockerService().getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(read);
    when(group.getCassandraMockerService().updateAddMapRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(),
            Mockito.anyString(), Mockito.anyString(), Mockito.any()))
        .thenReturn(new Response());
  }

  @Test
  public void addCertificateTemplateSucceeds() {
    Response response = executeInTenSeconds(certRequest(validTemplate()), Response.class);

    Assert.assertEquals(JsonKey.SUCCESS, response.get(JsonKey.RESPONSE));
    Assert.assertEquals(BATCH_ID, response.get(JsonKey.BATCH_ID));
    Assert.assertEquals(ACTIVITY_ID, response.get(JsonKey.ACTIVITYID));
    Mockito.verify(group.getCassandraMockerService(), Mockito.times(1))
        .updateAddMapRecord(
            Mockito.any(), Mockito.eq("sb_collection_tracking"), Mockito.eq("batches"),
            Mockito.anyMap(), Mockito.eq("cert_templates"), Mockito.eq(TEMPLATE_ID), Mockito.any());
  }

  @Test
  public void addCertificateTemplateSerializesNestedValuesToJsonStrings() {
    Map<String, Object> template = validTemplate();
    Map<String, Object> issuer = new HashMap<>();
    issuer.put("name", "issuer");
    template.put("issuer", issuer);
    template.put("signatoryList", new ArrayList<>(Arrays.asList(new HashMap<>())));

    executeInTenSeconds(certRequest(template), Response.class);

    ArgumentCaptor<Object> value = ArgumentCaptor.forClass(Object.class);
    Mockito.verify(group.getCassandraMockerService())
        .updateAddMapRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(),
            Mockito.anyString(), Mockito.anyString(), value.capture());
    Map<String, Object> stored = (Map<String, Object>) value.getValue();
    Assert.assertEquals("{\"name\":\"issuer\"}", stored.get("issuer"));
    Assert.assertEquals("[{}]", stored.get("signatoryList"));
    Assert.assertEquals(TEMPLATE_ID, stored.get(JsonKey.IDENTIFIER));
  }

  @Test
  public void addCertificateTemplateCopiesPreviewUrlToUrl() {
    Map<String, Object> template = validTemplate();
    template.put("previewUrl", "https://example.com/preview.pdf");

    executeInTenSeconds(certRequest(template), Response.class);

    ArgumentCaptor<Object> value = ArgumentCaptor.forClass(Object.class);
    Mockito.verify(group.getCassandraMockerService())
        .updateAddMapRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(),
            Mockito.anyString(), Mockito.anyString(), value.capture());
    Map<String, Object> stored = (Map<String, Object>) value.getValue();
    Assert.assertEquals("https://example.com/preview.pdf", stored.get(JsonKey.URL));
  }

  @Test
  public void addCertificateTemplateFailsWhenBatchNotFound() {
    Response empty = new Response();
    empty.put(JsonKey.RESPONSE, new ArrayList<>());
    when(group.getCassandraMockerService().getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(empty);

    ProjectCommonException exception =
        executeInTenSeconds(certRequest(validTemplate()), ProjectCommonException.class);

    Assert.assertEquals(ResponseCode.invalidCourseBatchId.getErrorCode(), exception.getCode());
    Mockito.verify(group.getCassandraMockerService(), Mockito.never())
        .updateAddMapRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(),
            Mockito.anyString(), Mockito.anyString(), Mockito.any());
  }

  private Map<String, Object> validTemplate() {
    Map<String, Object> template = new HashMap<>();
    template.put(JsonKey.IDENTIFIER, TEMPLATE_ID);
    template.put("name", "certificate");
    return template;
  }

  private Request certRequest(Map<String, Object> template) {
    Map<String, Object> batch = new HashMap<>();
    batch.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    batch.put(JsonKey.BATCH_ID, BATCH_ID);
    batch.put("template", template);
    Request request = new Request();
    request.setOperation("addCertificateToActivityBatch");
    request.getRequest().put(JsonKey.BATCH, batch);
    request.getContext().put(JsonKey.REQUESTED_BY, "userId");
    return request;
  }
}
