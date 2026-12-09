package controllers.courseenrollment;

import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.ConfigFactory;

import controllers.BaseApplicationTest;
import actors.DummyActor;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.modules.junit4.PowerMockRunner;
import org.sunbird.common.models.util.JsonKey;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import util.ACTOR_NAMES;
import util.Attrs;
import util.RequestInterceptor;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static util.TestUtil.mapToJson;

@RunWith(PowerMockRunner.class)
@PowerMockIgnore({"javax.management.*", "javax.net.ssl.*", "javax.security.*", "jdk.internal.reflect.*",
        "sun.security.ssl.*", "javax.net.ssl.*", "javax.crypto.*",
        "com.sun.org.apache.xerces.*", "javax.xml.*", "org.xml.*"})
public class CourseEnrollmentControllerTest extends BaseApplicationTest {

  String COURSE_ID = "courseId";
  String BATCH_ID = "batchId";
  String USER_ID = "userId";
  String ENROLL_BATCH_URL = "/v1/course/enroll";
  String UENROLL_BATCH_URL = "/v1/course/unenroll";
  String GET_ENROLLED_COURSES_URL = "/v1/user/courses/list/"+USER_ID;
  String GET_ENROLLED_COURSE_URL_V2 = "/v2/user/courses/list";
  String GET_ENROLLED_COURSE_URL_CACHE = "/v1/user/courses/list/" + USER_ID + "?cache=false";
  String BULK_ENROLL_URL = "/private/v1/course/enroll";
  String ADMIN_ENROLL_BATCH_URL = "/v1/course/admin/enroll";
  String ADMIN_UENROLL_BATCH_URL = "/v1/course/admin/unenroll";
  String ADMIN_GET_ENROLLED_COURSE_URL_V2 = "/v2/user/courses/admin/list";

  @Before
  public void before() {
    setup(Arrays.asList(ACTOR_NAMES.COURSE_ENROLMENT_ACTOR,ACTOR_NAMES.CONTENT_CONSUMPTION_ACTOR), DummyActor.class);
  }

  @Test
  public void testEnrollCourseBatchSuccess() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(COURSE_ID, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 200, result.status());
  }

  @Test
  public void testUnenrollCourseBatchSuccess() {

    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(UENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(COURSE_ID, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 200, result.status());
  }

  @Test
  public void testEnrollCourseBatchFailureWithoutCourseId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(null, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 400, result.status());
  }

  @Test
  public void testEnrollCourseBatchFailureWithoutBatchId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(COURSE_ID, null, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 400, result.status());
  }

  @Test
  public void testEnrollCourseBatchFailureWithoutUserId() {
    if (ConfigFactory.load().getBoolean(JsonKey.AUTH_ENABLED)) {
      PowerMockito.when(RequestInterceptor.verifyRequestData(Mockito.any())).thenReturn(JsonKey.ANONYMOUS);
      Http.RequestBuilder req =
              new Http.RequestBuilder()
                      .uri(ENROLL_BATCH_URL)
                      .bodyJson(createCourseEnrollmentRequest(COURSE_ID, BATCH_ID, null))
                      .method("POST");
      Result result = Helpers.route(application, req);
      Assert.assertEquals(401, result.status());
    }
  }

  @Test
  public void testUnenrollCourseBatchFailureWithoutCourseId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(UENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(null, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 400, result.status());
  }

  @Test
  public void testUnenrollCourseBatchFailureWithoutBatchId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(UENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(COURSE_ID, null, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 400, result.status());
  }

  @Test
  public void testUnenrollCourseBatchFailureWithoutUserId() {
    if (ConfigFactory.load().getBoolean(JsonKey.AUTH_ENABLED)) {
      PowerMockito.when(RequestInterceptor.verifyRequestData(Mockito.any())).thenReturn(JsonKey.ANONYMOUS);
      Http.RequestBuilder req =
              new Http.RequestBuilder()
                      .uri(UENROLL_BATCH_URL)
                      .bodyJson(createCourseEnrollmentRequest(COURSE_ID, BATCH_ID, null))
                      .method("POST");
      Result result = Helpers.route(application, req);
      Assert.assertEquals(401, result.status());
    }
  }

  @Test
  public void testGetEnrolledCoursesSuccess() {
    Http.RequestBuilder req =
            new Http.RequestBuilder().attr(Attrs.USER_ID, USER_ID)
                    .uri(GET_ENROLLED_COURSES_URL)
                    .method("GET");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 200, result.status());
  }

  @Test
  public void testGetUserEnrolledCourses() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(GET_ENROLLED_COURSE_URL_V2)
                    .bodyJson(createCourseEnrollmentRequest(null,null, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 200, result.status());
  }

  @Test
  public void testGetUserEnrolledCoursesWithCache() {
    Http.RequestBuilder req =
            new Http.RequestBuilder().attr(Attrs.USER_ID, USER_ID)
                    .uri(GET_ENROLLED_COURSE_URL_CACHE)
                    .method("GET");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 200, result.status());
  }

  @Test
  public void testBulkEnrollCourseSuccess() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(BULK_ENROLL_URL)
                    .bodyJson(createBulkEnrollmentRequest(JsonKey.COURSE_ID, COURSE_ID, BATCH_ID, Arrays.asList(USER_ID, "userId2")))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void testBulkEnrollCourseSuccessWithCollectionId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(BULK_ENROLL_URL)
                    .bodyJson(createBulkEnrollmentRequest(JsonKey.COLLECTION_ID, COURSE_ID, BATCH_ID, Arrays.asList(USER_ID)))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(200, result.status());
  }

  @Test
  public void testBulkEnrollCourseFailureWithoutCourseId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(BULK_ENROLL_URL)
                    .bodyJson(createBulkEnrollmentRequest(JsonKey.COURSE_ID, null, BATCH_ID, Arrays.asList(USER_ID)))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void testBulkEnrollCourseFailureWithoutBatchId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(BULK_ENROLL_URL)
                    .bodyJson(createBulkEnrollmentRequest(JsonKey.COURSE_ID, COURSE_ID, null, Arrays.asList(USER_ID)))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void testBulkEnrollCourseFailureWithoutUserIds() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(BULK_ENROLL_URL)
                    .bodyJson(createBulkEnrollmentRequest(JsonKey.COURSE_ID, COURSE_ID, BATCH_ID, null))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void testBulkEnrollCourseFailureWhenUserIdsIsNotAList() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(BULK_ENROLL_URL)
                    .bodyJson(createBulkEnrollmentRequest(JsonKey.COURSE_ID, COURSE_ID, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void testBulkEnrollCourseFailureWhenUserIdsIsEmpty() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(BULK_ENROLL_URL)
                    .bodyJson(createBulkEnrollmentRequest(JsonKey.COURSE_ID, COURSE_ID, BATCH_ID, Arrays.asList()))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(400, result.status());
  }

  @Test
  public void testBulkEnrollCourseFailureWhenUserIdIsNotString() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(BULK_ENROLL_URL)
                    .bodyJson(createBulkEnrollmentRequest(JsonKey.COURSE_ID, COURSE_ID, BATCH_ID, Arrays.asList(USER_ID, 123)))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals(400, result.status());
  }

  private JsonNode createBulkEnrollmentRequest(String courseKey, String courseId, String batchId, Object userIds) {
    Map<String, Object> innerMap = new HashMap<>();
    if (courseId != null) innerMap.put(courseKey, courseId);
    if (batchId != null) innerMap.put(JsonKey.BATCH_ID, batchId);
    if (userIds != null) innerMap.put("userIds", userIds);
    Map<String, Object> requestMap = new HashMap<>();
    requestMap.put(JsonKey.REQUEST, innerMap);
    return Json.parse(mapToJson(requestMap));
  }

  private JsonNode createCourseEnrollmentRequest(
      String courseId, String batchId, String userId) {
    Map<String, Object> innerMap = new HashMap<>();
    if (courseId != null) innerMap.put(JsonKey.COURSE_ID, courseId);
    if (batchId != null) innerMap.put(JsonKey.BATCH_ID, batchId);
    if (userId != null) innerMap.put(JsonKey.USER_ID, userId);
    Map<String, Object> requestMap = new HashMap<>();
    requestMap.put(JsonKey.REQUEST, innerMap);
    String data = mapToJson(requestMap);
    return Json.parse(data);
  }

  @Test
  public void testAdminEnrollCourseSuccess(){
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ADMIN_ENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(COURSE_ID, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 200, result.status());
  }

  @Test
  public void testAdminEnrollCourseFailureWithoutCourseId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ADMIN_ENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(null, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 400, result.status());
  }

  @Test
  public void testAdminEnrollCourseFailureWithoutBatchId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ADMIN_ENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(COURSE_ID, null, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 400, result.status());
  }

  @Test
  public void testAdminEnrollCourseFailureWithoutUserId() {
    if (ConfigFactory.load().getBoolean(JsonKey.AUTH_ENABLED)) {
      PowerMockito.when(RequestInterceptor.verifyRequestData(Mockito.any())).thenReturn(JsonKey.ANONYMOUS);
      Http.RequestBuilder req =
              new Http.RequestBuilder()
                      .uri(ADMIN_ENROLL_BATCH_URL)
                      .bodyJson(createCourseEnrollmentRequest(COURSE_ID, BATCH_ID, null))
                      .method("POST");
      Result result = Helpers.route(application, req);
      Assert.assertEquals(400, result.status());
    }
  }

  @Test
  public void testAdminUnenrollCourseSuccess(){
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ADMIN_UENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(COURSE_ID, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 200, result.status());
  }

  @Test
  public void testAdminUnenrollCourseBatchFailureWithoutCourseId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ADMIN_UENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(null, BATCH_ID, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 400, result.status());
  }

  @Test
  public void testAdminUnenrollCourseBatchFailureWithoutBatchId() {
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ADMIN_UENROLL_BATCH_URL)
                    .bodyJson(createCourseEnrollmentRequest(COURSE_ID, null, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 400, result.status());
  }

  @Test
  public void testAdminUnenrollCourseBatchFailureWithoutUserId() {
    if (ConfigFactory.load().getBoolean(JsonKey.AUTH_ENABLED)) {
      PowerMockito.when(RequestInterceptor.verifyRequestData(Mockito.any())).thenReturn(JsonKey.ANONYMOUS);
      Http.RequestBuilder req =
              new Http.RequestBuilder()
                      .uri(ADMIN_UENROLL_BATCH_URL)
                      .bodyJson(createCourseEnrollmentRequest(COURSE_ID, BATCH_ID, null))
                      .method("POST");
      Result result = Helpers.route(application, req);
      Assert.assertEquals(400, result.status());
    }
  }

  @Test
  public void testAdminGetUserEnrolledCourses(){
    Http.RequestBuilder req =
            new Http.RequestBuilder()
                    .uri(ADMIN_GET_ENROLLED_COURSE_URL_V2)
                    .bodyJson(createCourseEnrollmentRequest(null,null, USER_ID))
                    .method("POST");
    Result result = Helpers.route(application, req);
    Assert.assertEquals( 200, result.status());
  }
}
