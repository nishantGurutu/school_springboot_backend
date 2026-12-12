package com.school.management.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.management.demo.DemoEnquiryRepository;
import com.school.management.domain.user.Role;
import com.school.management.entity.UserEntity;
import com.school.management.repository.UserRepository;
import com.school.management.security.JwtService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc
class DemoEnquiryFlowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired DemoEnquiryRepository enquiries;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;
    @BeforeEach void clear(){enquiries.deleteAll();}
    Map<String,Object> request(){
        LocalDate date=LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(2);
        if(date.getDayOfWeek()==DayOfWeek.SUNDAY)date=date.plusDays(1);
        var data=new LinkedHashMap<String,Object>();data.put("name","QA Principal");data.put("school","QA School");data.put("email","demo@example.test");data.put("phone","+91 98765 43210");data.put("city","Jaipur");data.put("students","250–500");data.put("date",date.toString());data.put("time","12:00");data.put("consent",true);data.put("message","Show fees and attendance");return data;
    }
    String token(String email,Role role){
        if(users.findByEmailIgnoreCase(email).isEmpty())users.save(UserEntity.builder().email(email).password("unused").name("QA").role(role).build());
        return jwt.generateTokenPair(email).accessToken();
    }
    String support(){return token("support@schooldesk.com",Role.SUPPORT);}
    @Test void publicBookingAppearsInSupportLoginAndCanBeFollowedUp() throws Exception{
        assertEquals(Role.SUPPORT,users.findByEmailIgnoreCase("support@schooldesk.com").orElseThrow().getRole());
        var result=mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(request()))).andExpect(status().isCreated()).andReturn();
        String id=json.readTree(result.getResponse().getContentAsString()).get("id").asText();
        mvc.perform(get("/api/support/demos").header("Authorization","Bearer "+support())).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].id").value(id));
        long version=enquiries.findById(id).orElseThrow().getVersion();
        mvc.perform(patch("/api/support/demos/"+id).header("Authorization","Bearer "+support()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("status","contacted","supportNotes","Called, follow up tomorrow","version",version)))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("contacted")).andExpect(jsonPath("$.updatedBy").value("support@schooldesk.com"));
        assertEquals("Called, follow up tomorrow",enquiries.findById(id).orElseThrow().getSupportNotes());
        mvc.perform(get("/api/support/demos?status=contacted&q=QA").header("Authorization","Bearer "+support())).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/api/support/demos?status=new").header("Authorization","Bearer "+support())).andExpect(jsonPath("$.total").value(0));
        mvc.perform(patch("/api/support/demos/"+id).header("Authorization","Bearer "+support()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("status","completed","version",version)))).andExpect(status().isConflict());
    }
    @Test void supportLogsInThroughExistingAuthAndCannotReadSchoolRecords() throws Exception{
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"support@schooldesk.com\",\"password\":\"Support@SchoolDesk2026!\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("SUPPORT"));
        for(String path:List.of("/api/admin/stats","/api/students","/api/mobile/dashboard/home","/api/master-data","/api/chat/rooms"))mvc.perform(get(path).header("Authorization","Bearer "+support())).andExpect(status().isForbidden());
        mvc.perform(get("/api/profile/me").header("Authorization","Bearer "+support())).andExpect(status().isOk());
    }
    @Test void enquiryDataIsNotPublicOrAvailableToSchoolRoles() throws Exception{
        mvc.perform(get("/api/support/demos")).andExpect(status().isUnauthorized());
        for(Role role:List.of(Role.ADMIN,Role.TEACHER,Role.STUDENT,Role.PARENT))mvc.perform(get("/api/support/demos").header("Authorization","Bearer "+token("qa-"+role+"@example.test",role))).andExpect(status().isForbidden());
        mvc.perform(get("/api/support/demos").header("Authorization","Bearer "+token("qa-master@example.test",Role.MASTER_ADMIN))).andExpect(status().isOk());
    }
    @Test void validatesDateConsentAndDuplicateEmailCase() throws Exception{
        for(var patch:List.<Map<String,Object>>of(Map.of("consent",false),Map.of("date",LocalDate.now(ZoneId.of("Asia/Kolkata")).toString()),Map.of("email","invalid"),Map.of("name"," "),Map.of("website","spam"))){var d=request();d.putAll(patch);mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(d))).andExpect(status().isBadRequest());}
        var d=request();mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(d))).andExpect(status().isCreated());d.put("email","DEMO@example.test");mvc.perform(post("/api/demos").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(d))).andExpect(status().isConflict());assertEquals(1,enquiries.count());
    }
}
