package org.sunbird.learner.actors.activity;

import static org.powermock.api.mockito.PowerMockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;
import org.powermock.api.mockito.PowerMockito;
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
import org.sunbird.kafka.client.InstructionEventGenerator;
import org.sunbird.learner.util.ContentUtil;

@RunWith(PowerMockRunner.class)
@PrepareForTest({ServiceFactory.class, ContentUtil.class, InstructionEventGenerator.class})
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
public class ActivityEnrolmentActorTest extends SunbirdApplicationActorTest {

  private static final String ACTIVITY_ID = "activityId";
  private static final String BATCH_ID = "batchId";
  private static final String CF = "Competency Framework";
  private static final String REQUESTOR = "requestorId";

  private MockerBuilder.MockersGroup group;

  public ActivityEnrolmentActorTest() {
    init(ActivityEnrolmentActor.class);
  }

  @Before
  public void setUp() throws Exception {
    group =
        MockerBuilder.getFreshMockerGroup()
            .withCassandraMock(new CassandraMocker())
            .andStaticMock(ContentUtil.class);
    PowerMockito.mockStatic(InstructionEventGenerator.class);
    mockContent("Live", CF);
    // default: nobody is enrolled yet
    stubEnrollmentRead(null);
    when(group.getCassandraMockerService().batchInsert(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyList()))
        .thenReturn(new Response());
    when(group.getCassandraMockerService().updateRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.anyMap()))
        .thenReturn(new Response());
  }

  @Test
  public void activityEnrollInsertsNewUsersAndPushesEvent() throws Exception {
    Response response =
        executeInTenSeconds(enrollRequest(CF, Arrays.asList("u1", "u2")), Response.class);

    Assert.assertEquals("SUCCESS", response.get(JsonKey.RESPONSE));
    Assert.assertEquals(ACTIVITY_ID, response.get(JsonKey.ACTIVITYID));
    Assert.assertEquals(BATCH_ID, response.get(JsonKey.BATCH_ID));
    Assert.assertNull(response.get("alreadyEnrolledUsers"));
    Mockito.verify(group.getCassandraMockerService(), Mockito.times(1))
        .batchInsert(Mockito.any(), Mockito.anyString(), Mockito.eq("user_enrolments"), Mockito.argThat(
            (List<Map<String, Object>> rows) -> rows.size() == 2));
    PowerMockito.verifyStatic(InstructionEventGenerator.class, Mockito.times(1));
    InstructionEventGenerator.pushInstructionEvent(
        Mockito.eq(BATCH_ID), Mockito.any(), Mockito.anyMap());
  }

  @Test
  public void activityEnrollSkipsUsersAlreadyEnrolled() throws Exception {
    stubEnrollmentRead("u1");

    Response response =
        executeInTenSeconds(enrollRequest(CF, Arrays.asList("u1", "u2")), Response.class);

    Assert.assertEquals(Arrays.asList("u1"), response.get("alreadyEnrolledUsers"));
    Mockito.verify(group.getCassandraMockerService(), Mockito.times(1))
        .batchInsert(Mockito.any(), Mockito.anyString(), Mockito.eq("user_enrolments"), Mockito.argThat(
            (List<Map<String, Object>> rows) -> rows.size() == 1));
  }

  @Test
  public void activityEnrollForNonPrimaryTypeSkipsContentAndEvent() throws Exception {
    Response response =
        executeInTenSeconds(enrollRequest("Competency Level", Arrays.asList("u1")), Response.class);

    Assert.assertEquals("SUCCESS", response.get(JsonKey.RESPONSE));
    PowerMockito.verifyStatic(ContentUtil.class, Mockito.never());
    ContentUtil.getContent(Mockito.anyString(), Mockito.anyList());
    PowerMockito.verifyStatic(InstructionEventGenerator.class, Mockito.never());
    InstructionEventGenerator.pushInstructionEvent(Mockito.any(), Mockito.any(), Mockito.anyMap());
  }

  @Test
  public void activityEnrollFailsWhenActivityTypeDoesNotMatchContent() {
    mockContent("Live", "Competency Level");

    ProjectCommonException exception =
        executeInTenSeconds(enrollRequest(CF, Arrays.asList("u1")), ProjectCommonException.class);

    Assert.assertEquals(ResponseCode.invalidRequestParameter.getErrorCode(), exception.getCode());
    Mockito.verify(group.getCassandraMockerService(), Mockito.never())
        .batchInsert(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyList());
  }

  @Test
  public void activityEnrollFailsWhenContentIsNotLive() {
    mockContent("Draft", CF);

    ProjectCommonException exception =
        executeInTenSeconds(enrollRequest(CF, Arrays.asList("u1")), ProjectCommonException.class);

    Assert.assertEquals(ResponseCode.invalidCourseId.getErrorCode(), exception.getCode());
  }

  @Test
  public void activityUnenrollDeactivatesEnrolledUser() throws Exception {
    stubEnrollmentRead("u1");

    Response response =
        executeInTenSeconds(unenrollRequest(CF, Arrays.asList("u1", "u2")), Response.class);

    Assert.assertEquals(Arrays.asList("u1"), response.get("unenrolledUsers"));
    Assert.assertEquals(Arrays.asList("u2"), response.get("notEnrolledUsers"));
    Mockito.verify(group.getCassandraMockerService(), Mockito.times(1))
        .updateRecord(Mockito.any(), Mockito.anyString(), Mockito.eq("user_enrolments"),
            Mockito.anyMap(), Mockito.anyMap());
    PowerMockito.verifyStatic(InstructionEventGenerator.class, Mockito.times(1));
    InstructionEventGenerator.pushInstructionEvent(
        Mockito.eq(BATCH_ID), Mockito.any(), Mockito.anyMap());
  }

  @Test
  public void activityUnenrollReportsUsersNotEnrolled() throws Exception {
    Response response =
        executeInTenSeconds(unenrollRequest(CF, Arrays.asList("u1")), Response.class);

    Assert.assertEquals(Arrays.asList(), response.get("unenrolledUsers"));
    Assert.assertEquals(Arrays.asList("u1"), response.get("notEnrolledUsers"));
    Mockito.verify(group.getCassandraMockerService(), Mockito.never())
        .updateRecord(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.anyMap());
  }

  @Test
  public void listUserActivityEnrollmentsUsesRequestedByWhenUserIdAbsent() {
    List<Map<String, Object>> rows = new ArrayList<>();
    rows.add(enrollmentRow("u1", ACTIVITY_ID, true));
    rows.add(enrollmentRow("u1", "otherActivity", false));
    stubUserEnrollments(rows);
    Request request = new Request();
    request.setOperation("listUserActivityEnrollments");
    request.getContext().put(JsonKey.REQUESTED_BY, "u1");

    Response response = executeInTenSeconds(request, Response.class);

    Map<String, Object> result = (Map<String, Object>) response.get(JsonKey.RESPONSE);
    Assert.assertEquals("u1", result.get(JsonKey.USER_ID));
    Assert.assertEquals(2, result.get(JsonKey.COUNT));
    Assert.assertEquals(2, ((List<?>) result.get("enrollments")).size());
  }

  @Test
  public void listUserActivityEnrollmentsFailsWithoutAnyUserId() {
    Request request = new Request();
    request.setOperation("listUserActivityEnrollments");

    ProjectCommonException exception =
        executeInTenSeconds(request, ProjectCommonException.class);

    Assert.assertEquals(ResponseCode.mandatoryParamsMissing.getErrorCode(), exception.getCode());
  }

  @Test
  public void listActivityEnrollmentsReturnsOnlyActiveByDefault() {
    List<Map<String, Object>> rows = new ArrayList<>();
    rows.add(enrollmentRow("u1", ACTIVITY_ID, true));
    rows.add(enrollmentRow("u2", ACTIVITY_ID, false));
    stubBatchEnrollmentView(rows);

    Response response = executeInTenSeconds(listActivityRequest(null), Response.class);

    Map<String, Object> result = (Map<String, Object>) response.get(JsonKey.RESPONSE);
    Assert.assertEquals(1, result.get(JsonKey.COUNT));
    Assert.assertEquals(Boolean.TRUE, result.get("activeOnly"));
  }

  @Test
  public void listActivityEnrollmentsIncludesInactiveWhenRequested() {
    List<Map<String, Object>> rows = new ArrayList<>();
    rows.add(enrollmentRow("u1", ACTIVITY_ID, true));
    rows.add(enrollmentRow("u2", ACTIVITY_ID, false));
    stubBatchEnrollmentView(rows);

    Response response = executeInTenSeconds(listActivityRequest(false), Response.class);

    Map<String, Object> result = (Map<String, Object>) response.get(JsonKey.RESPONSE);
    Assert.assertEquals(2, result.get(JsonKey.COUNT));
  }

  private void mockContent(String status, String primaryCategory) {
    Map<String, Object> content = new HashMap<>();
    content.put("status", status);
    content.put("primaryCategory", primaryCategory);
    content.put("leafNodesCount", 1);
    content.put("batches", new ArrayList<>());
    Map<String, Object> response = new HashMap<>();
    response.put("content", content);
    when(ContentUtil.getContent(Mockito.anyString(), Mockito.anyList())).thenReturn(response);
  }

  /** Returns an active enrolment for {@code activeUserId} on read, and no row for anyone else. */
  private void stubEnrollmentRead(String activeUserId) {
    when(group.getCassandraMockerService().getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.eq("user_enrolments"), Mockito.any(), Mockito.any()))
        .thenAnswer(
            new Answer<Response>() {
              @Override
              public Response answer(InvocationOnMock invocation) {
                Map<String, Object> key = (Map<String, Object>) invocation.getArguments()[3];
                List<Map<String, Object>> rows = new ArrayList<>();
                if (activeUserId != null && activeUserId.equals(key.get("userid"))) {
                  rows.add(enrollmentRow(activeUserId, ACTIVITY_ID, true));
                }
                return responseWith(rows);
              }
            });
  }

  private void stubBatchEnrollmentView(List<Map<String, Object>> rows) {
    when(group.getCassandraMockerService().getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.eq("enrollments_by_batch"), Mockito.any(), Mockito.any()))
        .thenReturn(responseWith(rows));
  }

  private void stubUserEnrollments(List<Map<String, Object>> rows) {
    when(group.getCassandraMockerService().getRecordsByIndexedProperty(
            Mockito.anyString(), Mockito.anyString(), Mockito.eq("userid"), Mockito.any(), Mockito.any()))
        .thenReturn(responseWith(rows));
  }

  private Map<String, Object> enrollmentRow(String userId, String activityId, boolean active) {
    Map<String, Object> row = new HashMap<>();
    row.put("userid", userId);
    row.put("activityid", activityId);
    row.put("activitytype", CF);
    row.put("batchid", BATCH_ID);
    row.put("active", active);
    row.put("progress", 0);
    row.put("status", 0);
    return row;
  }

  private Response responseWith(List<Map<String, Object>> rows) {
    Response response = new Response();
    response.put(JsonKey.RESPONSE, rows);
    return response;
  }

  private Request enrollRequest(String activityType, List<String> userIds) {
    Request request = activityRequest("activityEnroll", activityType);
    request.getRequest().put("userIds", userIds);
    return request;
  }

  private Request unenrollRequest(String activityType, List<String> userIds) {
    Request request = activityRequest("activityUnenroll", activityType);
    request.getRequest().put("userIds", userIds);
    return request;
  }

  private Request listActivityRequest(Boolean activeOnly) {
    Request request = activityRequest("listActivityEnrollments", CF);
    if (activeOnly != null) {
      request.getRequest().put("activeOnly", activeOnly);
    }
    return request;
  }

  private Request activityRequest(String operation, String activityType) {
    Request request = new Request();
    request.setOperation(operation);
    request.getRequest().put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    request.getRequest().put(JsonKey.ACTIVITYTYPE, activityType);
    request.getRequest().put(JsonKey.BATCH_ID, BATCH_ID);
    request.getContext().put(JsonKey.REQUESTED_BY, REQUESTOR);
    return request;
  }
}
