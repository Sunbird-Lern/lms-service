package controllers.activity;

import static util.TestUtil.mapToJson;

import actors.DummyActor;
import com.fasterxml.jackson.databind.JsonNode;
import controllers.BaseApplicationTest;
import java.util.Arrays;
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
public class ActivityEnrollmentControllerTest extends BaseApplicationTest {

  String ACTIVITY_ID = "activityId";
  String ACTIVITY_TYPE = "Competency Framework";
  String BATCH_ID = "batchId";
  String USER_ID = "userId";
  String ENROLL_URL = "/v1/activity/enroll";
  String PRIVATE_ENROLL_URL = "/private/v1/activity/enroll";
  String UNENROLL_URL = "/v1/activity/unenroll";
  String LIST_USER_ENROLLMENTS_URL = "/v1/user/activity/enrollment/list";
  String LIST_ACTIVITY_ENROLLMENTS_URL = "/v1/activity/enrollment/list";

  @Before
  public void before() {
    setup(ACTOR_NAMES.ACTIVITY_ENROLMENT_ACTOR, DummyActor.class);
  }

  @Test
  public void enrollActivitySuccess() {
    Result result = Helpers.route(application, request(ENROLL_URL, "POST", enrollBody(Arrays.asList(USER_ID))));
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void privateEnrollActivitySuccess() {
    Result result =
        Helpers.route(application, request(PRIVATE_ENROLL_URL, "POST", enrollBody(Arrays.asList(USER_ID))));
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void enrollActivityFailsWithoutActivityId() {
    Map<String, Object> body = enrollBody(Arrays.asList(USER_ID));
    body.remove(JsonKey.ACTIVITYID);
    Result result = Helpers.route(application, request(ENROLL_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void enrollActivityFailsWithoutActivityType() {
    Map<String, Object> body = enrollBody(Arrays.asList(USER_ID));
    body.remove(JsonKey.ACTIVITYTYPE);
    Result result = Helpers.route(application, request(ENROLL_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void enrollActivityFailsWithoutBatchId() {
    Map<String, Object> body = enrollBody(Arrays.asList(USER_ID));
    body.remove(JsonKey.BATCH_ID);
    Result result = Helpers.route(application, request(ENROLL_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void enrollActivityFailsWithoutUserIds() {
    Map<String, Object> body = enrollBody(null);
    Result result = Helpers.route(application, request(ENROLL_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void enrollActivityFailsWhenUserIdsIsNotAList() {
    Map<String, Object> body = enrollBody(null);
    body.put(JsonKey.USER_IDs, USER_ID);
    Result result = Helpers.route(application, request(ENROLL_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void enrollActivityFailsWhenUserIdsIsEmpty() {
    Result result = Helpers.route(application, request(ENROLL_URL, "POST", enrollBody(Arrays.asList())));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void enrollActivityFailsWhenUserIdIsBlank() {
    Result result =
        Helpers.route(application, request(ENROLL_URL, "POST", enrollBody(Arrays.asList(USER_ID, " "))));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void unenrollActivitySuccess() {
    Result result = Helpers.route(application, request(UNENROLL_URL, "POST", enrollBody(Arrays.asList(USER_ID))));
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void unenrollActivityFailsWithoutBatchId() {
    Map<String, Object> body = enrollBody(Arrays.asList(USER_ID));
    body.remove(JsonKey.BATCH_ID);
    Result result = Helpers.route(application, request(UNENROLL_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void unenrollActivityFailsWithoutUserIds() {
    Result result = Helpers.route(application, request(UNENROLL_URL, "POST", enrollBody(null)));
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void listUserActivityEnrollmentsSuccess() {
    Http.RequestBuilder req =
        new Http.RequestBuilder().uri(LIST_USER_ENROLLMENTS_URL).method("POST").bodyJson(emptyRequest());
    Result result = Helpers.route(application, req);
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void listActivityEnrollmentsSuccess() {
    Map<String, Object> body = new HashMap<>();
    body.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    body.put(JsonKey.ACTIVITYTYPE, ACTIVITY_TYPE);
    body.put(JsonKey.BATCH_ID, BATCH_ID);
    body.put("activeOnly", true);
    Result result = Helpers.route(application, request(LIST_ACTIVITY_ENROLLMENTS_URL, "POST", body));
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void listActivityEnrollmentsFailsWithoutBatchId() {
    Map<String, Object> body = new HashMap<>();
    body.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    body.put(JsonKey.ACTIVITYTYPE, ACTIVITY_TYPE);
    Result result = Helpers.route(application, request(LIST_ACTIVITY_ENROLLMENTS_URL, "POST", body));
    Assert.assertEquals(400, result.status());
  }

  private Map<String, Object> enrollBody(java.util.List<String> userIds) {
    Map<String, Object> body = new HashMap<>();
    body.put(JsonKey.ACTIVITYID, ACTIVITY_ID);
    body.put(JsonKey.ACTIVITYTYPE, ACTIVITY_TYPE);
    body.put(JsonKey.BATCH_ID, BATCH_ID);
    if (userIds != null) {
      body.put(JsonKey.USER_IDs, userIds);
    }
    return body;
  }

  private Http.RequestBuilder request(String uri, String method, Map<String, Object> body) {
    Map<String, Object> requestMap = new HashMap<>();
    requestMap.put(JsonKey.REQUEST, body);
    JsonNode json = Json.parse(mapToJson(requestMap));
    return new Http.RequestBuilder().uri(uri).bodyJson(json).method(method);
  }

  private JsonNode emptyRequest() {
    Map<String, Object> requestMap = new HashMap<>();
    requestMap.put(JsonKey.REQUEST, new HashMap<>());
    return Json.parse(mapToJson(requestMap));
  }
}
