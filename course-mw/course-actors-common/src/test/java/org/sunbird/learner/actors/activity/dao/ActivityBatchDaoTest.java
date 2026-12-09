package org.sunbird.learner.actors.activity.dao;

import static org.powermock.api.mockito.PowerMockito.mock;
import static org.powermock.api.mockito.PowerMockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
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
import org.sunbird.learner.actors.activity.impl.ActivityBatchDaoImpl;
import org.sunbird.models.activity.ActivityBatch;

@RunWith(PowerMockRunner.class)
@PrepareForTest({ServiceFactory.class})
@PowerMockIgnore("javax.management.*")
public class ActivityBatchDaoTest {

  private CassandraOperation cassandraOperation;
  private ActivityBatchDao activityBatchDao;

  @Before
  public void beforeEachTest() {
    PowerMockito.mockStatic(ServiceFactory.class);
    cassandraOperation = mock(CassandraOperationImpl.class);
    when(ServiceFactory.getInstance()).thenReturn(cassandraOperation);
    activityBatchDao = new ActivityBatchDaoImpl();
  }

  private ActivityBatch activityBatch() {
    ActivityBatch activityBatch = new ActivityBatch();
    activityBatch.setBatchId("batchId");
    activityBatch.setActivityId("activityId");
    activityBatch.setActivityType("Competency Framework");
    activityBatch.setName("batch name");
    activityBatch.setCreatedFor(Arrays.asList("orgId"));
    activityBatch.setStartDate(new Date());
    activityBatch.setEndDate(new Date());
    activityBatch.setEnrollmentType("open");
    activityBatch.setStatus(1);
    return activityBatch;
  }

  private Response responseWith(List<Map<String, Object>> rows) {
    Response response = new Response();
    response.put(JsonKey.RESPONSE, rows);
    return response;
  }

  private Map<String, Object> batchRow() {
    Map<String, Object> row = new HashMap<>();
    row.put("batchId", "batchId");
    row.put("activityId", "activityId");
    row.put("activityType", "Competency Framework");
    row.put("name", "batch name");
    row.put("status", 1);
    row.put(JsonKey.PARTICIPANT, "should be removed");
    return row;
  }

  @Test
  public void createActivityBatchSuccess() {
    when(cassandraOperation.insertRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap()))
        .thenReturn(new Response());
    Response response = activityBatchDao.create(null, activityBatch());
    Assert.assertNotNull(response);
    Mockito.verify(cassandraOperation, Mockito.times(1))
        .insertRecord(Mockito.any(), Mockito.eq("sb_collection_tracking"), Mockito.eq("batches"), Mockito.anyMap());
  }

  @Test
  public void updateActivityBatchSuccess() {
    Map<String, Object> attributes = new HashMap<>();
    attributes.put("name", "new name");
    attributes.put(JsonKey.ACTIVITYID, "activityId");
    attributes.put(JsonKey.BATCH_ID, "batchId");
    when(cassandraOperation.updateRecord(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.anyMap()))
        .thenReturn(new Response());

    Response response = activityBatchDao.update(null, "activityId", "batchId", attributes);

    Assert.assertNotNull(response);
    ArgumentCaptor<Map> attributeCaptor = ArgumentCaptor.forClass(Map.class);
    ArgumentCaptor<Map> keyCaptor = ArgumentCaptor.forClass(Map.class);
    Mockito.verify(cassandraOperation)
        .updateRecord(Mockito.any(), Mockito.anyString(), Mockito.anyString(), attributeCaptor.capture(), keyCaptor.capture());
    Assert.assertEquals("activityId", keyCaptor.getValue().get(JsonKey.ACTIVITYID));
    Assert.assertEquals("batchId", keyCaptor.getValue().get(JsonKey.BATCH_ID));
    Assert.assertTrue(attributeCaptor.getValue().containsKey("name"));
    Assert.assertFalse(attributeCaptor.getValue().containsKey(JsonKey.ACTIVITYID));
    Assert.assertFalse(attributeCaptor.getValue().containsKey(JsonKey.BATCH_ID));
  }

  @Test
  public void readActivityBatchSuccess() {
    when(cassandraOperation.getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(responseWith(new ArrayList<>(Arrays.asList(batchRow()))));

    ActivityBatch batch = activityBatchDao.readById("activityId", "batchId", null);

    Assert.assertNotNull(batch);
    Assert.assertEquals("batchId", batch.getBatchId());
    Assert.assertEquals("activityId", batch.getActivityId());
    Assert.assertEquals("Competency Framework", batch.getActivityType());
  }

  @Test
  public void readActivityBatchNotFound() {
    when(cassandraOperation.getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(responseWith(new ArrayList<>()));
    try {
      activityBatchDao.readById("activityId", "batchId", null);
      Assert.fail("expected invalid batch id error");
    } catch (ProjectCommonException e) {
      Assert.assertEquals(ResponseCode.invalidCourseBatchId.getErrorCode(), e.getCode());
    }
  }

  @Test
  public void getActivityBatchReturnsFirstRow() {
    when(cassandraOperation.getRecordByIdentifier(
            Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(responseWith(new ArrayList<>(Arrays.asList(batchRow()))));

    Map<String, Object> batch = activityBatchDao.getActivityBatch(null, "activityId", "batchId");

    Assert.assertEquals("batch name", batch.get("name"));
  }

  @Test
  public void listByActivityIdRemovesParticipantData() {
    when(cassandraOperation.getRecordsByCompositeKey(
            Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(responseWith(new ArrayList<>(Arrays.asList(batchRow()))));

    List<Map<String, Object>> batches = activityBatchDao.listByActivityId(null, "activityId");

    Assert.assertEquals(1, batches.size());
    Assert.assertFalse(batches.get(0).containsKey(JsonKey.PARTICIPANT));
  }

  @Test
  public void listByActivityIdReturnsEmptyListWhenNoRows() {
    Response response = new Response();
    when(cassandraOperation.getRecordsByCompositeKey(
            Mockito.anyString(), Mockito.anyString(), Mockito.anyMap(), Mockito.any()))
        .thenReturn(response);

    List<Map<String, Object>> batches = activityBatchDao.listByActivityId(null, "activityId");

    Assert.assertNotNull(batches);
    Assert.assertTrue(batches.isEmpty());
  }

  @Test
  public void addCertificateTemplateToActivityBatchSuccess() {
    Map<String, Object> templateDetails = new HashMap<>();
    templateDetails.put("name", "template");
    activityBatchDao.addCertificateTemplateToActivityBatch(
        null, "activityId", "batchId", "templateId", templateDetails);
    Mockito.verify(cassandraOperation, Mockito.times(1))
        .updateAddMapRecord(
            Mockito.any(),
            Mockito.eq("sb_collection_tracking"),
            Mockito.eq("batches"),
            Mockito.anyMap(),
            Mockito.eq("cert_templates"),
            Mockito.eq("templateId"),
            Mockito.eq(templateDetails));
  }

  @Test
  public void removeCertificateTemplateFromActivityBatchSuccess() {
    activityBatchDao.removeCertificateTemplateFromActivityBatch(
        null, "activityId", "batchId", "templateId");
    Mockito.verify(cassandraOperation, Mockito.times(1))
        .updateRemoveMapRecord(
            Mockito.any(),
            Mockito.eq("sb_collection_tracking"),
            Mockito.eq("batches"),
            Mockito.anyMap(),
            Mockito.eq("cert_templates"),
            Mockito.eq("templateId"));
  }
}
