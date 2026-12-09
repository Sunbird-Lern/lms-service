package org.sunbird.learner.actors.activity.dao;

import static org.powermock.api.mockito.PowerMockito.mock;
import static org.powermock.api.mockito.PowerMockito.when;

import java.sql.Timestamp;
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
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.sunbird.cassandra.CassandraOperation;
import org.sunbird.cassandraimpl.CassandraOperationImpl;
import org.sunbird.common.exception.ProjectCommonException;
import org.sunbird.common.models.response.Response;
import org.sunbird.common.models.util.JsonKey;
import org.sunbird.common.responsecode.ResponseCode;
import org.sunbird.helper.ServiceFactory;
import org.sunbird.learner.actors.activity.impl.ActivityEnrollmentDaoImpl;
import org.sunbird.models.activity.ActivityUserEnrolment;

@RunWith(PowerMockRunner.class)
@PrepareForTest({ServiceFactory.class})
@PowerMockIgnore("javax.management.*")
public class ActivityEnrollmentDaoTest {

  private CassandraOperation cassandraOperation;
  private ActivityEnrollmentDao activityEnrollmentDao;

  @Before
  public void beforeEachTest() {
    PowerMockito.mockStatic(ServiceFactory.class);
    cassandraOperation = mock(CassandraOperationImpl.class);
    when(ServiceFactory.getInstance()).thenReturn(cassandraOperation);
    activityEnrollmentDao = new ActivityEnrollmentDaoImpl();
  }

  private Map<String, Object> enrollmentData() {
    Map<String, Object> data = new HashMap<>();
    data.put("userid", "userId");
    data.put("activityid", "activityId");
    data.put("activitytype", "Competency Framework");
    data.put("batchid", "batchId");
    data.put("active", true);
    data.put("progress", 0);
    data.put("status", 0);
    data.put("enrolled_date", new Timestamp(System.currentTimeMillis()));
    return data;
  }

  private Response responseWith(List<Map<String, Object>> rows) {
    Response response = new Response();
    response.put(JsonKey.RESPONSE, rows);
    return response;
  }

  private void stubRead(List<Map<String, Object>> rows) {
    when(cassandraOperation.getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.any(), Mockito.any()))
        .thenReturn(responseWith(rows));
  }

  @Test
  public void createEnrollmentSuccess() {
    when(cassandraOperation.insertRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap()))
        .thenReturn(new Response());
    Assert.assertNotNull(activityEnrollmentDao.create(null, enrollmentData()));
    Mockito.verify(cassandraOperation, Mockito.times(1))
        .insertRecord(Mockito.any(), Mockito.anyString(), Mockito.eq("user_enrolments"), Mockito.anyMap());
  }

  @Test
  public void createEnrollmentFailsWhenPrimaryKeyMissing() {
    Map<String, Object> data = enrollmentData();
    data.remove("batchid");
    try {
      activityEnrollmentDao.create(null, data);
      Assert.fail("expected missing field error");
    } catch (ProjectCommonException e) {
      Assert.assertTrue(e.getMessage().contains("batchid"));
    }
    Mockito.verify(cassandraOperation, Mockito.never())
        .insertRecord(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap());
  }

  @Test
  public void createEnrollmentFailsWhenPrimaryKeyBlank() {
    Map<String, Object> data = enrollmentData();
    data.put("userid", "  ");
    try {
      activityEnrollmentDao.create(null, data);
      Assert.fail("expected blank field error");
    } catch (ProjectCommonException e) {
      Assert.assertTrue(e.getMessage().contains("cannot be empty"));
    }
  }

  @Test
  public void createEnrollmentFailsWhenActiveIsNotBoolean() {
    Map<String, Object> data = enrollmentData();
    data.put("active", "yes");
    try {
      activityEnrollmentDao.create(null, data);
      Assert.fail("expected invalid parameter error");
    } catch (ProjectCommonException e) {
      Assert.assertEquals(ResponseCode.invalidParameterValue.getErrorCode(), e.getCode());
    }
  }

  @Test
  public void createEnrollmentFailsWhenStatusIsNotInteger() {
    Map<String, Object> data = enrollmentData();
    data.put("status", "started");
    try {
      activityEnrollmentDao.create(null, data);
      Assert.fail("expected invalid parameter error");
    } catch (ProjectCommonException e) {
      Assert.assertNotNull(e.getCode());
    }
  }

  @Test
  public void batchInsertSuccess() {
    when(cassandraOperation.batchInsert(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyList()))
        .thenReturn(new Response());
    Response response =
        activityEnrollmentDao.batchInsert(null, Arrays.asList(enrollmentData(), enrollmentData()));
    Assert.assertNotNull(response);
    Mockito.verify(cassandraOperation, Mockito.times(1))
        .batchInsert(Mockito.any(), Mockito.anyString(), Mockito.eq("user_enrolments"), Mockito.anyList());
  }

  @Test
  public void batchInsertFailsOnAnyInvalidRecord() {
    Map<String, Object> invalid = enrollmentData();
    invalid.remove("activityid");
    try {
      activityEnrollmentDao.batchInsert(null, Arrays.asList(enrollmentData(), invalid));
      Assert.fail("expected missing field error");
    } catch (ProjectCommonException e) {
      Assert.assertTrue(e.getMessage().contains("activityid"));
    }
    Mockito.verify(cassandraOperation, Mockito.never())
        .batchInsert(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyList());
  }

  @Test
  public void updateEnrollmentSuccess() {
    Map<String, Object> updateData = new HashMap<>();
    updateData.put("active", false);
    updateData.put("batchid", "batchId");
    when(cassandraOperation.updateRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.anyMap()))
        .thenReturn(new Response());
    Assert.assertNotNull(
        activityEnrollmentDao.update(null, "userId", "activityId", "Competency Framework", "batchId", updateData));
    Mockito.verify(cassandraOperation, Mockito.times(1))
        .updateRecord(Mockito.any(), Mockito.anyString(), Mockito.eq("user_enrolments"),
            Mockito.argThat(m -> !((Map) m).containsKey("batchid") && ((Map) m).containsKey("active")),
            Mockito.anyMap());
  }

  @Test
  public void updateEnrollmentRejectsMissingUserId() {
    try {
      activityEnrollmentDao.update(null, " ", "activityId", "Competency Framework", "batchId", new HashMap<>());
      Assert.fail("expected validation error");
    } catch (ProjectCommonException e) {
      Assert.assertTrue(e.getMessage().contains("userId"));
    }
  }

  @Test
  public void updateEnrollmentRejectsEmptyUpdateData() {
    try {
      activityEnrollmentDao.update(null, "userId", "activityId", "Competency Framework", "batchId", new HashMap<>());
      Assert.fail("expected validation error");
    } catch (ProjectCommonException e) {
      Assert.assertTrue(e.getMessage().contains("updateData"));
    }
  }

  @Test
  public void readEnrollmentReturnsNullWhenAbsent() {
    stubRead(new ArrayList<>());
    Assert.assertNull(activityEnrollmentDao.read(null, "userId", "activityId", "Competency Framework", "batchId"));
    Assert.assertNull(activityEnrollmentDao.getEnrollment(null, "userId", "activityId", "Competency Framework", "batchId"));
  }

  @Test
  public void readEnrollmentMapsRowToModel() {
    Map<String, Object> row = enrollmentData();
    row.put("addedby", "adder");
    stubRead(new ArrayList<>(Arrays.asList(row)));

    ActivityUserEnrolment enrolment =
        activityEnrollmentDao.read(null, "userId", "activityId", "Competency Framework", "batchId");

    Assert.assertNotNull(enrolment);
    Assert.assertEquals("userId", enrolment.getUserid());
    Assert.assertEquals("batchId", enrolment.getBatchid());
    Assert.assertTrue(enrolment.isActive());
    Assert.assertEquals("adder", enrolment.getAddedby());
    Assert.assertTrue(activityEnrollmentDao.isUserEnrolled(null, "userId", "activityId", "Competency Framework", "batchId"));
  }

  @Test
  public void isUserEnrolledFalseWhenInactive() {
    Map<String, Object> row = enrollmentData();
    row.put("active", false);
    stubRead(new ArrayList<>(Arrays.asList(row)));
    Assert.assertFalse(
        activityEnrollmentDao.isUserEnrolled(null, "userId", "activityId", "Competency Framework", "batchId"));
  }

  @Test
  public void deleteEnrollmentRejectsMissingBatchId() {
    try {
      activityEnrollmentDao.delete(null, "userId", "activityId", "Competency Framework", "");
      Assert.fail("expected validation error");
    } catch (ProjectCommonException e) {
      Assert.assertTrue(e.getMessage().contains("batchId"));
    }
  }

  @Test
  public void deleteEnrollmentSuccess() {
    Response response =
        activityEnrollmentDao.delete(null, "userId", "activityId", "Competency Framework", "batchId");
    Assert.assertEquals("SUCCESS", response.get(JsonKey.RESPONSE));
    Mockito.verify(cassandraOperation, Mockito.times(1))
        .deleteRecord(Mockito.anyString(), Mockito.eq("user_enrolments"), Mockito.anyMap(), Mockito.any());
  }

  @Test
  public void getActiveUsersInBatchFiltersInactiveAndOtherActivities() {
    Map<String, Object> active = enrollmentData();
    Map<String, Object> inactive = enrollmentData();
    inactive.put("userid", "inactiveUser");
    inactive.put("active", false);
    Map<String, Object> otherActivity = enrollmentData();
    otherActivity.put("userid", "otherActivityUser");
    otherActivity.put("activityid", "otherActivity");
    when(cassandraOperation.getRecordsByIndexedProperty(
            Mockito.anyString(), Mockito.anyString(), Mockito.eq("batchid"), Mockito.any(), Mockito.any()))
        .thenReturn(responseWith(new ArrayList<>(Arrays.asList(active, inactive, otherActivity))));

    List<String> users =
        activityEnrollmentDao.getActiveUsersInBatch(null, "activityId", "Competency Framework", "batchId");

    Assert.assertEquals(Arrays.asList("userId"), users);
  }

  @Test
  public void getBatchParticipantsIncludesInactiveWhenNotActiveOnly() {
    Map<String, Object> inactive = enrollmentData();
    inactive.put("userid", "inactiveUser");
    inactive.put("active", false);
    when(cassandraOperation.getRecordsByIndexedProperty(
            Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.any(), Mockito.any()))
        .thenReturn(responseWith(new ArrayList<>(Arrays.asList(inactive))));

    List<String> users =
        activityEnrollmentDao.getBatchParticipants(null, "activityId", "Competency Framework", "batchId", false);

    Assert.assertEquals(Arrays.asList("inactiveUser"), users);
  }

  @Test
  public void getBatchParticipantsEmptyWhenNoRows() {
    when(cassandraOperation.getRecordsByIndexedProperty(
            Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.any(), Mockito.any()))
        .thenReturn(new Response());
    Assert.assertTrue(
        activityEnrollmentDao.getBatchParticipants(null, "activityId", "Competency Framework", "batchId", true).isEmpty());
  }

  @Test
  public void listUserEnrollmentsFiltersByActivityIds() {
    Map<String, Object> first = enrollmentData();
    Map<String, Object> second = enrollmentData();
    second.put("activityid", "activityTwo");
    when(cassandraOperation.getRecordsByIndexedProperty(
            Mockito.anyString(), Mockito.anyString(), Mockito.eq("userid"), Mockito.any(), Mockito.any()))
        .thenReturn(responseWith(new ArrayList<>(Arrays.asList(first, second))));

    List<Map<String, Object>> all = activityEnrollmentDao.listUserEnrollments(null, "userId", null);
    List<Map<String, Object>> filtered =
        activityEnrollmentDao.listUserEnrollments(null, "userId", Arrays.asList("activityTwo"));

    Assert.assertEquals(2, all.size());
    Assert.assertEquals(1, filtered.size());
    Assert.assertEquals("activityTwo", filtered.get(0).get("activityid"));
  }

  @Test
  public void getBatchEnrollmentsRejectsMissingActivityId() {
    try {
      activityEnrollmentDao.getBatchEnrollments(null, "", "Competency Framework", "batchId", true);
      Assert.fail("expected validation error");
    } catch (ProjectCommonException e) {
      Assert.assertTrue(e.getMessage().contains("activityId"));
    }
  }

  @Test
  public void getBatchEnrollmentsActiveOnlyFilter() {
    Map<String, Object> active = enrollmentData();
    Map<String, Object> inactive = enrollmentData();
    inactive.put("userid", "inactiveUser");
    inactive.put("active", false);
    stubRead(new ArrayList<>(Arrays.asList(active, inactive)));

    Assert.assertEquals(
        1,
        activityEnrollmentDao
            .getBatchEnrollments(null, "activityId", "Competency Framework", "batchId", true)
            .size());
    Assert.assertEquals(
        2,
        activityEnrollmentDao
            .getBatchEnrollments(null, "activityId", "Competency Framework", "batchId", false)
            .size());
    Mockito.verify(cassandraOperation, Mockito.atLeastOnce())
        .getRecordByIdentifier(
            Mockito.any(), Mockito.eq("sb_collection_tracking"), Mockito.eq("enrollments_by_batch"),
            Mockito.any(), Mockito.any());
  }

  @Test
  public void getBatchEnrollmentsEmptyWhenViewHasNoRows() {
    stubRead(new ArrayList<>());
    Assert.assertTrue(
        activityEnrollmentDao
            .getBatchEnrollments(null, "activityId", "Competency Framework", "batchId", true)
            .isEmpty());
  }
}
