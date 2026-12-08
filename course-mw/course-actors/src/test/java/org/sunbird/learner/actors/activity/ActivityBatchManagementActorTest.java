package org.sunbird.learner.actors.activity;

import static org.powermock.api.mockito.PowerMockito.when;

import akka.dispatch.Futures;
import java.lang.reflect.Field;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.sunbird.application.test.SunbirdApplicationActorTest;
import org.sunbird.builder.mocker.CassandraMocker;
import org.sunbird.builder.mocker.MockerBuilder;
import org.sunbird.builder.mocker.UserOrgMocker;
import org.sunbird.common.exception.ProjectCommonException;
import org.sunbird.common.inf.ElasticSearchService;
import org.sunbird.common.models.response.Response;
import org.sunbird.common.models.util.JsonKey;
import org.sunbird.common.models.util.ProjectUtil;
import org.sunbird.common.request.Request;
import org.sunbird.common.responsecode.ResponseCode;
import org.sunbird.helper.ServiceFactory;
import org.sunbird.kafka.client.InstructionEventGenerator;
import org.sunbird.learner.util.ActivityBatchUtil;
import org.sunbird.learner.util.ContentUtil;
import org.sunbird.userorg.UserOrgServiceImpl;

@RunWith(PowerMockRunner.class)
@PrepareForTest({
  ServiceFactory.class,
  UserOrgServiceImpl.class,
  ContentUtil.class,
  InstructionEventGenerator.class
})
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
public class ActivityBatchManagementActorTest extends SunbirdApplicationActorTest {

  private static final String ACTIVITY_ID = "activityId";
  private static final String BATCH_ID = "batchId";
  private static final String USER_ID = "userId";
  private static final String ORG_ID = "orgId";
  private static final String CF = "Competency Framework";

  private MockerBuilder.MockersGroup group;
  private ElasticSearchService esService;

  public ActivityBatchManagementActorTest() {
    init(ActivityBatchManagementActor.class);
  }

  @Before
  public void setUp() throws Exception {
    group =
        MockerBuilder.getFreshMockerGroup()
            .withCassandraMock(new CassandraMocker())
            .withUserOrgMock(new UserOrgMocker())
            .andStaticMock(ContentUtil.class);
    PowerMockito.mockStatic(InstructionEventGenerator.class);

    // ActivityBatchUtil keeps its ES client in a static field, so swap in a fresh mock per test.
    esService = Mockito.mock(ElasticSearchService.class);
    Field esField = ActivityBatchUtil.class.getDeclaredField("esUtil");
    esField.setAccessible(true);
    esField.set(null, esService);
    when(esService.save(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap()))
        .thenReturn(Futures.successful("esId"));
    when(esService.getDataByIdentifier(Mockito.any(), Mockito.anyString(), Mockito.anyString()))
        .thenReturn(Futures.successful(existingBatchRow()));

    Map<String, Object> org = new HashMap<>();
    org.put(JsonKey.ID, ORG_ID);
    when(group.getUserOrgMockerService().getOrganisationById(Mockito.anyString())).thenReturn(org);
    when(group.getCassandraMockerService().insertRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap()))
        .thenReturn(new Response());
    when(group.getCassandraMockerService().updateRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.anyMap()))
        .thenReturn(new Response());
    when(group.getCassandraMockerService().getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(responseWith(existingBatchRow()));
  }

  @Test
  public void createBatchForCompetencyFrameworkUpdatesCollectionAndPushesEvent() throws Exception {
    mockContent("Live", CF, 1);
    Response response = executeInTenSeconds(createRequest("createBatch", null, CF), Response.class);

    Assert.assertNotNull(response.get(JsonKey.BATCH_ID));
    Mockito.verify(group.getCassandraMockerService(), Mockito.times(1))
        .insertRecord(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap());
    PowerMockito.verifyStatic(ContentUtil.class, Mockito.times(1));
    ContentUtil.updateCollection(Mockito.any(), Mockito.eq(ACTIVITY_ID), Mockito.anyMap());
    PowerMockito.verifyStatic(InstructionEventGenerator.class, Mockito.times(1));
    InstructionEventGenerator.pushInstructionEvent(
        Mockito.eq((String) response.get(JsonKey.BATCH_ID)), Mockito.any(), Mockito.anyMap());
  }

  @Test
  public void createBatchForNonPrimaryActivityTypeSkipsContentAndEvent() throws Exception {
    Response response =
        executeInTenSeconds(createRequest("createBatch", null, "Competency Level"), Response.class);

    Assert.assertNotNull(response.get(JsonKey.BATCH_ID));
    PowerMockito.verifyStatic(ContentUtil.class, Mockito.never());
    ContentUtil.getContent(Mockito.anyString(), Mockito.anyList());
    PowerMockito.verifyStatic(InstructionEventGenerator.class, Mockito.never());
    InstructionEventGenerator.pushInstructionEvent(Mockito.any(), Mockito.any(), Mockito.anyMap());
  }

  @Test
  public void createBatchIgnoresBatchIdFromRequestForPublicCreate() {
    mockContent("Live", CF, 1);
    Response response =
        executeInTenSeconds(createRequest("createBatch", "requestedBatchId", CF), Response.class);

    Assert.assertNotEquals("requestedBatchId", response.get(JsonKey.BATCH_ID));
  }

  @Test
  public void privateCreateBatchHonoursBatchIdFromRequest() {
    mockContent("Live", CF, 1);
    Response response =
        executeInTenSeconds(createRequest("privateCreateBatch", "requestedBatchId", CF), Response.class);

    Assert.assertEquals("requestedBatchId", response.get(JsonKey.BATCH_ID));
  }

  @Test
  public void createBatchFailsWhenOrganisationIsInvalid() {
    mockContent("Live", CF, 1);
    when(group.getUserOrgMockerService().getOrganisationById(Mockito.anyString()))
        .thenReturn(Collections.emptyMap());

    ProjectCommonException exception =
        executeInTenSeconds(createRequest("createBatch", null, CF), ProjectCommonException.class);

    Assert.assertEquals(ResponseCode.invalidOrgId.getErrorCode(), exception.getCode());
    Mockito.verify(group.getCassandraMockerService(), Mockito.never())
        .insertRecord(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap());
  }

  @Test
  public void createBatchFailsWhenContentIsNotLive() {
    mockContent("Draft", CF, 1);

    ProjectCommonException exception =
        executeInTenSeconds(createRequest("createBatch", null, CF), ProjectCommonException.class);

    Assert.assertEquals(ResponseCode.invalidCourseId.getErrorCode(), exception.getCode());
  }

  @Test
  public void createBatchFailsWhenContentHasNoLeafNodes() {
    mockContent("Live", CF, 0);

    ProjectCommonException exception =
        executeInTenSeconds(createRequest("createBatch", null, CF), ProjectCommonException.class);

    Assert.assertEquals(ResponseCode.invalidCourseId.getErrorCode(), exception.getCode());
  }

  @Test
  public void createBatchFailsWhenActivityTypeDoesNotMatchPrimaryCategory() {
    mockContent("Live", "Competency Level", 1);

    ProjectCommonException exception =
        executeInTenSeconds(createRequest("createBatch", null, CF), ProjectCommonException.class);

    Assert.assertEquals(ResponseCode.invalidRequestParameter.getErrorCode(), exception.getCode());
  }

  @Test
  public void updateBatchSucceeds() {
    mockContent("Live", CF, 1);
    Request request = createUpdateRequest(true);

    Response response = executeInTenSeconds(request, Response.class);

    Assert.assertEquals(BATCH_ID, response.get(JsonKey.BATCH_ID));
    Mockito.verify(group.getCassandraMockerService(), Mockito.times(1))
        .updateRecord(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.anyMap());
  }

  @Test
  public void updateBatchWithoutStatusDoesNotFail() {
    mockContent("Live", CF, 1);

    Response response = executeInTenSeconds(createUpdateRequest(false), Response.class);

    Assert.assertEquals(BATCH_ID, response.get(JsonKey.BATCH_ID));
  }

  @Test
  public void listBatchesReturnsRowsForActivity() {
    when(group.getCassandraMockerService().getRecordsByCompositeKey(
            Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(responseWith(existingBatchRow()));
    Request request = new Request();
    request.setOperation("getActivityBatches");
    request.getContext().put(JsonKey.ACTIVITYID, ACTIVITY_ID);

    Response response = executeInTenSeconds(request, Response.class);

    List<?> batches = (List<?>) response.get(JsonKey.RESPONSE);
    Assert.assertEquals(1, batches.size());
  }

  @Test
  public void unsupportedOperationFails() {
    Request request = new Request();
    request.setOperation("unknownOperation");

    ProjectCommonException exception =
        executeInTenSeconds(request, ProjectCommonException.class);

    Assert.assertNotNull(exception);
  }

  private void mockContent(String status, String primaryCategory, int leafNodesCount) {
    Map<String, Object> content = new HashMap<>();
    content.put("status", status);
    content.put("primaryCategory", primaryCategory);
    content.put("leafNodesCount", leafNodesCount);
    content.put("batches", new java.util.ArrayList<>());
    Map<String, Object> response = new HashMap<>();
    response.put("content", content);
    when(ContentUtil.getContent(Mockito.anyString(), Mockito.anyList())).thenReturn(response);
  }

  private Request createRequest(String operation, String batchId, String activityType) {
    Map<String, Object> body = new HashMap<>();
    body.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    body.put(JsonKey.ACTIVITYTYPE, activityType);
    body.put(JsonKey.NAME, "batch name");
    body.put(JsonKey.ENROLLMENT_TYPE, JsonKey.OPEN);
    body.put(JsonKey.START_DATE, today());
    body.put(JsonKey.COURSE_CREATED_FOR, Arrays.asList(ORG_ID));
    if (batchId != null) {
      body.put(JsonKey.BATCH_ID, batchId);
    }
    Request request = new Request();
    request.setOperation(operation);
    request.setRequest(body);
    request.getContext().put(JsonKey.REQUESTED_BY, USER_ID);
    return request;
  }

  private Request createUpdateRequest(boolean withStatus) {
    Map<String, Object> body = new HashMap<>();
    body.put(JsonKey.BATCH_ID, BATCH_ID);
    body.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    body.put(JsonKey.ACTIVITYTYPE, CF);
    body.put(JsonKey.NAME, "updated name");
    body.put(JsonKey.COURSE_CREATED_FOR, Arrays.asList(ORG_ID));
    if (withStatus) {
      body.put(JsonKey.STATUS, 1);
    }
    Request request = new Request();
    request.setOperation("updateBatch");
    request.setRequest(body);
    request.getContext().put(JsonKey.REQUESTED_BY, USER_ID);
    return request;
  }

  private Map<String, Object> existingBatchRow() {
    Map<String, Object> row = new HashMap<>();
    row.put(JsonKey.BATCH_ID, BATCH_ID);
    row.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    row.put(JsonKey.ACTIVITYTYPE, CF);
    row.put(JsonKey.NAME, "batch name");
    row.put(JsonKey.CREATED_BY, USER_ID);
    row.put(JsonKey.STATUS, 1);
    return row;
  }

  private Response responseWith(Map<String, Object> row) {
    Response response = new Response();
    response.put(JsonKey.RESPONSE, new ArrayList<>(Collections.singletonList(row)));
    return response;
  }

  private String today() {
    SimpleDateFormat format = ProjectUtil.getDateFormatter("yyyy-MM-dd");
    return format.format(new Date());
  }
}
