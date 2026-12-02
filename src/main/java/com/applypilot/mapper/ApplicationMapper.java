package com.applypilot.mapper;

import com.applypilot.dto.application.ApplicationSummaryResponse;
import com.applypilot.dto.applicationEvents.ApplicationEventResponse;
import com.applypilot.dto.generatedAnswers.GeneratedAnswerResponse;
import com.applypilot.entity.Application;
import com.applypilot.entity.ApplicationEvent;
import com.applypilot.entity.GeneratedAnswer;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring", uses = JobMapper.class)
public interface ApplicationMapper {

    @Mapping(source = "job.company", target = "company")
    @Mapping(source = "job.role", target = "role")
    ApplicationSummaryResponse toSummary(Application application);

    ApplicationEventResponse toEventResponse(ApplicationEvent event);
    List<ApplicationEventResponse> toEventResponses(List<ApplicationEvent> events);
    GeneratedAnswerResponse toAnswerResponse(GeneratedAnswer answer);
    List<GeneratedAnswerResponse> toAnswerResponses(List<GeneratedAnswer> answers);
}