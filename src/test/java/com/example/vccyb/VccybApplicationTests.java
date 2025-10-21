package com.example.vccyb;

import com.example.vccyb.Model.Person;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class VccybApplicationTests {

    @Autowired
    private Person person;

	@Test
	void contextLoads() {
        val name = person.getName();
    }

}
