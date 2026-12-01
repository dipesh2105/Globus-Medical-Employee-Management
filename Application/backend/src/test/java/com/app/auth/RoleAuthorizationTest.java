package com.app.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.app.employee.DepartmentController;
import com.app.employee.DepartmentRepository;
import com.app.employee.EmployeeController;
import com.app.employee.EmployeeDeleteResponse;
import com.app.employee.EmployeeService;
import com.app.report.ReportController;
import com.app.report.ReportExportService;
import com.app.report.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {EmployeeController.class, ReportController.class, DepartmentController.class})
@Import(SecurityConfig.class)
class RoleAuthorizationTest {
    private static final String VALID_EMPLOYEE = """
            {"name":"Avery Chen","department":"Engineering","email":"avery@example.com","status":"Active"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeService employeeService;
    @MockitoBean
    private DepartmentRepository departmentRepository;
    @MockitoBean
    private ReportService reportService;
    @MockitoBean
    private ReportExportService reportExportService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private DatabaseUserDetailsService userDetailsService;

    @Test
    void anonymousRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/employees")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = Roles.USER)
    @SuppressWarnings("null")
    void userCanReadEmployeeDirectory() throws Exception {
        when(employeeService.findEmployees(any(), any(), any(), any())).thenReturn(Page.empty());
        mockMvc.perform(get("/api/employees")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = Roles.USER)
    void userCannotModifyEmployees() throws Exception {
        mockMvc.perform(post("/api/employees").contentType(MediaType.APPLICATION_JSON).content(VALID_EMPLOYEE))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/employees/1")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = Roles.USER)
    void userCannotViewReports() throws Exception {
        mockMvc.perform(get("/api/reports/summary")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = Roles.ADMIN)
    @SuppressWarnings("null")
    void adminCanDeleteEmployees() throws Exception {
        when(employeeService.softDelete(anyLong())).thenReturn(new EmployeeDeleteResponse(1L, true));
        mockMvc.perform(delete("/api/employees/1")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = Roles.ADMIN)
    void invalidPhoneIsRejectedByServerValidation() throws Exception {
        String body = """
                {"name":"Avery Chen","department":"Engineering","email":"avery@example.com",
                 "phone":"call me","status":"Active"}
                """;
        mockMvc.perform(post("/api/employees").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }
}
