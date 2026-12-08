package org.sunbird.learner.util;

import static org.powermock.api.mockito.PowerMockito.mock;
import static org.powermock.api.mockito.PowerMockito.when;

import akka.dispatch.Futures;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.modules.junit4.PowerMockRunner;
import org.sunbird.common.exception.ProjectCommonException;
import org.sunbird.common.inf.ElasticSearchService;
import org.sunbird.common.models.util.JsonKey;
import org.sunbird.common.models.util.ProjectUtil;
import org.sunbird.common.request.RequestContext;
import org.sunbird.common.responsecode.ResponseCode;
import org.sunbird.models.activity.ActivityBatch;

@RunWith(PowerMockRunner.class)
@PowerMockIgnore("javax.management.*")
public class ActivityBatchUtilTest {

  private static final String DATE_FORMAT = "yyyy-MM-dd";
  private ElasticSearchService esService;

  /**
   * ActivityBatchUtil holds its ES client in a static field that is created once per class load,
   * so each test swaps in a fresh mock instead of re-mocking EsClientFactory.
   */
  @Before
  public void setUp() throws Exception {
    esService = mock(ElasticSearchService.class);
    Field esField = ActivityBatchUtil.class.getDeclaredField("esUtil");
    esField.setAccessible(true);
    esField.set(null, esService);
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
    activityBatch.setEnrollmentEndDate(new Date());
    activityBatch.setEnrollmentType("open");
    activityBatch.setStatus(1);
    activityBatch.setCreatedDate(new Date());
    return activityBatch;
  }

  @Test
  public void cassandraMappingSetsEndOfDayOnEndDate() {
    Map<String, Object> map = ActivityBatchUtil.cassandraActivityBatchMapping(activityBatch(), DATE_FORMAT);

    Assert.assertTrue(map.get("endDate") instanceof Date);
    Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone(ProjectUtil.getConfigValue(JsonKey.SUNBIRD_TIMEZONE)));
    calendar.setTime((Date) map.get("endDate"));
    Assert.assertEquals(23, calendar.get(Calendar.HOUR_OF_DAY));
    Assert.assertEquals(59, calendar.get(Calendar.MINUTE));
    Assert.assertEquals("batchId", map.get(JsonKey.BATCH_ID));
  }

  @Test
  public void cassandraMappingKeepsStartDateAsDate() {
    Map<String, Object> map = ActivityBatchUtil.cassandraActivityBatchMapping(activityBatch(), DATE_FORMAT);
    Assert.assertTrue(map.get("startDate") instanceof Date);
    Assert.assertTrue(map.get("createdDate") instanceof Date);
  }

  @Test
  public void esMappingFormatsDatesAndAddsCertTemplates() throws Exception {
    ActivityBatch batch = activityBatch();
    Map<String, Object> certTemplates = new HashMap<>();
    certTemplates.put("templateId", "{\"name\":\"x\"}");
    batch.setCertTemplates(certTemplates);

    Map<String, Object> map = ActivityBatchUtil.esActivityBatchMapping(batch, DATE_FORMAT);

    String startDate = (String) map.get("startDate");
    Assert.assertTrue(startDate.matches("\\d{4}-\\d{2}-\\d{2}"));
    Assert.assertTrue(((String) map.get("createdDate")).matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}:\\d{3}.*"));
    Assert.assertEquals(certTemplates, map.get("certTemplates"));
  }

  @Test
  public void esMappingPutsNullForMissingDates() throws Exception {
    ActivityBatch batch = activityBatch();
    batch.setStartDate(null);
    Map<String, Object> map = ActivityBatchUtil.esActivityBatchMapping(batch, DATE_FORMAT);
    Assert.assertTrue(map.containsKey("startDate"));
    Assert.assertNull(map.get("startDate"));
  }

  @Test
  public void syncActivityBatchForegroundSavesWithBatchIdAsIdentifier() {
    when(esService.save(Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyMap()))
        .thenReturn(Futures.successful("batchId"));
    Map<String, Object> data = new HashMap<>();
    data.put("name", "batch name");

    ActivityBatchUtil.syncActivityBatchForeground(null, "batchId", data);

    Assert.assertEquals("batchId", data.get(JsonKey.ID));
    Assert.assertEquals("batchId", data.get(JsonKey.IDENTIFIER));
    Mockito.verify(esService, Mockito.times(1))
        .save(Mockito.any(), Mockito.eq(ProjectUtil.EsType.activityBatch.getTypeName()), Mockito.eq("batchId"), Mockito.anyMap());
  }

  @Test
  public void validateActivityBatchReturnsExistingBatch() {
    Map<String, Object> existing = new HashMap<>();
    existing.put(JsonKey.ACTIVITYID, "activityId");
    when(esService.getDataByIdentifier(Mockito.any(), Mockito.anyString(), Mockito.anyString()))
        .thenReturn(Futures.successful(existing));

    Map<String, Object> result = ActivityBatchUtil.validateActivityBatch(null, "activityId", "batchId");

    Assert.assertEquals("activityId", result.get(JsonKey.ACTIVITYID));
  }

  @Test
  public void validateActivityBatchFailsWhenNotFound() {
    when(esService.getDataByIdentifier(Mockito.any(), Mockito.anyString(), Mockito.anyString()))
        .thenReturn(Futures.successful(Collections.emptyMap()));
    try {
      ActivityBatchUtil.validateActivityBatch(null, "activityId", "batchId");
      Assert.fail("expected not found error");
    } catch (ProjectCommonException e) {
      Assert.assertEquals(ResponseCode.CLIENT_ERROR.getErrorCode(), e.getCode());
      Assert.assertEquals("No such batchId exists", e.getMessage());
    }
  }

  @Test
  public void validateActivityBatchFailsWhenLinkedToOtherActivity() {
    Map<String, Object> existing = new HashMap<>();
    existing.put(JsonKey.ACTIVITYID, "otherActivity");
    when(esService.getDataByIdentifier(Mockito.any(), Mockito.anyString(), Mockito.anyString()))
        .thenReturn(Futures.successful(existing));
    try {
      ActivityBatchUtil.validateActivityBatch(null, "activityId", "batchId");
      Assert.fail("expected mismatch error");
    } catch (ProjectCommonException e) {
      Assert.assertEquals("batchId is not linked with activityId", e.getMessage());
    }
  }
}
