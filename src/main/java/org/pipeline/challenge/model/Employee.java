package org.pipeline.challenge.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Employee {

        private String id;

        @JsonProperty("employee_name")
        private String name;

        @JsonProperty("employee_salary")
        private String salary;

        @JsonProperty("employee_age")
        private String age;

        @JsonProperty("profile_image")
        private String profileImage;


        @JsonIgnore
        private String department;
        @JsonIgnore
        private String ageGroup;
        @JsonIgnore
        private Boolean valid = false;
}
