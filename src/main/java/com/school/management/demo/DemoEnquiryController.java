package com.school.management.demo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
public class DemoEnquiryController {
    private final DemoEnquiryRepository repository;
    private final Map<String,Attempt> attempts=new ConcurrentHashMap<>();
    private static final Set<String> STATUSES=Set.of("new","contacted","confirmed","completed","cancelled");
    private record Attempt(Instant start,int count) {}
    public DemoEnquiryController(DemoEnquiryRepository repository){this.repository=repository;}
    public record Request(
        @NotBlank @Size(min=2,max=120) String name,
        @NotBlank @Size(min=2,max=120) String school,
        @NotBlank @Email @Size(max=180) String email,
        @NotBlank @Pattern(regexp="\\+?[0-9 ()-]{10,20}") String phone,
        @NotBlank @Size(min=2,max=120) String city,
        @NotBlank @Pattern(regexp="Under 250|250–500|501–1,000|1,001–2,500|2,500\\+") String students,
        @NotNull LocalDate date,
        @NotBlank @Pattern(regexp="10:00|12:00|15:00|17:00") String time,
        @Size(max=1500) String message,
        @NotNull @AssertTrue Boolean consent,
        @Size(max=0) String website) {
        public Request {
            name=trim(name);school=trim(school);email=email==null?null:email.trim().toLowerCase(Locale.ROOT);
            phone=trim(phone);city=trim(city);message=trim(message);
        }
        private static String trim(String s){return s==null?null:s.trim();}
    }
    public record Update(@NotBlank String status,@Size(max=2000) String supportNotes,@NotNull Long version) {}

    @PostMapping("/api/demos")
    public ResponseEntity<?> create(@Valid @RequestBody Request request,HttpServletRequest servletRequest){
        limit(servletRequest.getRemoteAddr());
        LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
        if(!request.date().isAfter(today)||request.date().isAfter(today.plusDays(60))||request.date().getDayOfWeek()==DayOfWeek.SUNDAY)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose Monday–Saturday, from tomorrow to 60 days ahead.");
        if(repository.existsByEmailAndDateAndTime(request.email(),request.date(),request.time()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"You already requested this demo time. Choose another time.");
        DemoEnquiry d=new DemoEnquiry();d.setName(request.name());d.setSchool(request.school());d.setEmail(request.email());d.setPhone(request.phone());
        d.setCity(request.city());d.setStudents(request.students());d.setDate(request.date());d.setTime(request.time());d.setMessage(request.message());d.setConsent(true);
        try{repository.saveAndFlush(d);}catch(DataIntegrityViolationException e){throw new ResponseStatusException(HttpStatus.CONFLICT,"This demo request already exists.");}
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(Map.of("id",d.getId(),"status","requested","message","Your request is saved. Our team will confirm your preferred time."));
    }

    @GetMapping("/api/support/demos")
    public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="") String status,@RequestParam(defaultValue="") String q){
        if(page<1||page>100000||(!status.isEmpty()&&!STATUSES.contains(status))||q.length()>120)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid enquiry filters.");
        String term=q.trim().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_");
        Specification<DemoEnquiry> filter=(root,query,cb)->{
            var predicates=new ArrayList<jakarta.persistence.criteria.Predicate>();
            if(!status.isEmpty())predicates.add(cb.equal(root.get("status"),status));
            if(!term.isEmpty())predicates.add(cb.or(cb.like(cb.lower(root.get("school")),"%"+term+"%",'\\'),cb.like(cb.lower(root.get("email")),"%"+term+"%",'\\'),cb.like(cb.lower(root.get("name")),"%"+term+"%",'\\')));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        var results=repository.findAll(filter,PageRequest.of(page-1,20,Sort.by(Sort.Order.desc("createdAt"),Sort.Order.desc("id"))));
        Map<String,Long> counts=new LinkedHashMap<>();counts.put("all",repository.count());STATUSES.stream().sorted().forEach(s->counts.put(s,repository.countByStatus(s)));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("items",results.getContent(),"page",page,"total",results.getTotalElements(),"pages",results.getTotalPages(),"counts",counts));
    }

    @PatchMapping("/api/support/demos/{id}") @Transactional
    public DemoEnquiry update(@PathVariable String id,@Valid @RequestBody Update update,Principal principal){
        if(!STATUSES.contains(update.status()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid status.");
        var d=repository.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found."));
        if(!Objects.equals(d.getVersion(),update.version()))throw new ResponseStatusException(HttpStatus.CONFLICT,"This enquiry changed. Refresh and try again.");
        d.setStatus(update.status());if(update.supportNotes()!=null)d.setSupportNotes(update.supportNotes().trim());
        d.setUpdatedAt(Instant.now());d.setUpdatedBy(principal.getName());return repository.saveAndFlush(d);
    }

    private void limit(String ip){
        Instant now=Instant.now();
        if(attempts.size()>10000)attempts.entrySet().removeIf(e->e.getValue().start().plusSeconds(900).isBefore(now));
        if(!attempts.containsKey(ip)&&attempts.size()>10000)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Please try again later.");
        var attempt=attempts.compute(ip,(key,old)->old==null||old.start().plusSeconds(900).isBefore(now)?new Attempt(now,1):new Attempt(old.start(),old.count()+1));
        if(attempt.count()>30)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many requests. Please try again in 15 minutes.");
    }
}
