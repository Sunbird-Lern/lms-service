package controllers.activity;

import static util.TestUtil.mapToJson;

import actors.DummyActor;
import com.fasterxml.jackson.databind.JsonNode;
import controllers.BaseApplicationTest;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.modules.junit4.PowerMockRunner;
import org.sunbird.common.models.util.JsonKey;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import util.ACTOR_NAMES;

@RunWith(PowerMockRunner.class)
@PowerMockIgnore({"javax.management.*", "javax.net.ssl.*", "javax.security.*", "jdk.internal.reflect.*",
        "sun.security.ssl.*", "javax.net.ssl.*", "javax.crypto.*",
        "com.sun.org.apache.xerces.*", "javax.xml.*", "org.xml.*"})
public class ActivityBatchControllerTest extends BaseApplicationTest {

  String ACTIVITY_ID = "activityId";
  String ACTIVITY_TYPE = "Competency Framework";
  String BATCH_ID = "batchId";
  String CREATE_BATCH_URL = "/v1/batch/create";
  String PRIVATE_CREATE_BATCH_URL = "/private/v1/batch/create";
  String UPDATE_BATCH_URL = "/v1/batch/update";
  String LIST_BATCH_URL = "/v1/batch/list/" + ACTIVITY_ID;
  String PRIVATE_LIST_BATCH_URL = "/private/v1/batch/list/" + ACTIVITY_ID;

  @Before
  public void before() {
    setup(ACTOR_NAMES.ACTIVITY_BATCH_MANAGEMENT_ACTOR, DummyActor.class);
  }

  @Test
  public void createBatchSuccess() {
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", createBody(true)));
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void createBatchWithoutEndDateSuccess() {
    Map<String, Object> body = createBody(false);
    body.remove(JsonKey.END_DATE);
    body.remove(JsonKey.ENROLLMENT_END_DATE);
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void privateCreateBatchSuccess() {
    Map<String, Object> body = createBody(true);
    body.put(JsonKey.BATCH_ID, BATCH_ID);
    Result result = Helpers.route(application, request(PRIVATE_CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void createBatchFailsWithoutActivityId() {
    Map<String, Object> body = createBody(true);
    body.remove(JsonKey.ACTIVITYID);
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWithoutActivityType() {
    Map<String, Object> body = createBody(true);
    body.remove(JsonKey.ACTIVITYTYPE);
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWithoutName() {
    Map<String, Object> body = createBody(true);
    body.remove(JsonKey.NAME);
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWithoutStartDate() {
    Map<String, Object> body = createBody(true);
    body.remove(JsonKey.START_DATE);
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWithInvalidEnrolmentType() {
    Map<String, Object> body = createBody(true);
    body.put(JsonKey.ENROLLMENT_TYPE, "invite");
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWithoutEnrolmentType() {
    Map<String, Object> body = createBody(true);
    body.remove(JsonKey.ENROLLMENT_TYPE);
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWhenStartDateIsInThePast() {
    Map<String, Object> body = createBody(true);
    body.put(JsonKey.START_DATE, dateOffset(-1));
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWhenStartDateIsNotAValidDate() {
    Map<String, Object> body = createBody(true);
    body.put(JsonKey.START_DATE, "2026/13/45");
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWhenEndDateIsNotAfterStartDate() {
    Map<String, Object> body = createBody(true);
    body.put(JsonKey.END_DATE, body.get(JsonKey.START_DATE));
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWhenEnrollmentEndDateIsBeforeStartDate() {
    Map<String, Object> body = createBody(true);
    body.put(JsonKey.ENROLLMENT_END_DATE, dateOffset(0));
    body.put(JsonKey.START_DATE, dateOffset(1));
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void createBatchFailsWhenCreatedForIsNotAList() {
    Map<String, Object> body = createBody(true);
    body.put(JsonKey.COURSE_CREATED_FOR, "orgId");
    Result result = Helpers.route(application, request(CREATE_BATCH_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void updateBatchSuccess() {
    Map<String, Object> body = updateBody();
    body.put(JsonKey.STATUS, 1);
    Result result = Helpers.route(application, request(UPDATE_BATCH_URL, "PATCH", body));
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void updateBatchFailsWithoutBatchId() {
    Map<String, Object> body = updateBody();
    body.remove(JsonKey.BATCH_ID);
    Result result = Helpers.route(application, request(UPDATE_BATCH_URL, "PATCH", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void updateBatchFailsWithoutActivityType() {
    Map<String, Object> body = updateBody();
    body.remove(JsonKey.ACTIVITYTYPE);
    Result result = Helpers.route(application, request(UPDATE_BATCH_URL, "PATCH", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void updateBatchFailsWithUnknownStatus() {
    Map<String, Object> body = updateBody();
    body.put(JsonKey.STATUS, 9);
    Result result = Helpers.route(application, request(UPDATE_BATCH_URL, "PATCH", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void listBatchesSuccess() {
    Http.RequestBuilder req =
        new Http.RequestBuilder().uri(LIST_BATCH_URL).method("GET");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void listBatchesPrivateSuccess() {
    Http.RequestBuilder req =
        new Http.RequestBuilder().uri(PRIVATE_LIST_BATCH_URL).method("GET");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(200, result.status());
  }

  private Http.RequestBuilder request(String uri, String method, Map<String, Object> body) {
    Map<String, Object> requestMap = new HashMap<>();
    requestMap.put(JsonKey.REQUEST, body);
    JsonNode json = Json.parse(mapToJson(requestMap));
    return new Http.RequestBuilder().uri(uri).bodyJson(json).method(method);
  }

  private Map<String, Object> createBody(boolean withEndDates) {
    Map<String, Object> body = new HashMap<>();
    body.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    body.put(JsonKey.ACTIVITYTYPE, ACTIVITY_TYPE);
    body.put(JsonKey.NAME, "batch name");
    body.put(JsonKey.ENROLLMENT_TYPE, JsonKey.OPEN);
    body.put(JsonKey.START_DATE, dateOffset(1));
    if (withEndDates) {
      body.put(JsonKey.ENROLLMENT_END_DATE, dateOffset(10));
      body.put(JsonKey.END_DATE, dateOffset(30));
    }
    body.put(JsonKey.COURSE_CREATED_FOR, Arrays.asList("orgId"));
    return body;
  }

  private Map<String, Object> updateBody() {
    Map<String, Object> body = new HashMap<>();
    body.put(JsonKey.BATCH_ID, BATCH_ID);
    body.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    body.put(JsonKey.ACTIVITYTYPE, ACTIVITY_TYPE);
    body.put(JsonKey.NAME, "updated name");
    return body;
  }

  private String dateOffset(int days) {
    Calendar calendar = Calendar.getInstance();
    calendar.add(Calendar.DAY_OF_MONTH, days);
    return new SimpleDateFormat("yyyy-MM-dd").format(calendar.getTime());
  }
}
