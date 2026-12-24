package dev.sentinel.sentinel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;
import java.util.*;
@WebMvcTest(SentinelController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties={"lab.operator-password=op-test","lab.viewer-password=view-test"})
class AuthorizationTest {
 @Autowired MockMvc mvc;
 @MockitoBean ServiceMonitor monitor;
 @MockitoBean IncidentStore store;
 @MockitoBean Investigator investigator;
 @Test void anonymousCannotRead() throws Exception {mvc.perform(get("/api/sentinel/overview")).andExpect(status().isUnauthorized());}
 @Test void viewerCanReadButCannotInjectFault() throws Exception {
  when(monitor.snapshots()).thenReturn(List.of());when(store.list()).thenReturn(List.of());when(store.counts()).thenReturn(Map.of());
  mvc.perform(get("/api/sentinel/overview").with(httpBasic("viewer","view-test"))).andExpect(status().isOk());
  mvc.perform(post("/api/sentinel/faults").with(httpBasic("viewer","view-test")).header("X-Lab-Request","sentinel-ui").contentType("application/json").content("{\"service\":\"payment\",\"mode\":\"ERROR\"}")).andExpect(status().isForbidden());
  verify(monitor,never()).setMode(anyString(),any());
 }
 @Test void operatorNeedsCustomHeader() throws Exception {
  mvc.perform(post("/api/sentinel/faults").with(httpBasic("operator","op-test")).header("X-Lab-Request","invalid").contentType("application/json").content("{\"service\":\"payment\",\"mode\":\"ERROR\"}")).andExpect(status().isForbidden());
 }
}
