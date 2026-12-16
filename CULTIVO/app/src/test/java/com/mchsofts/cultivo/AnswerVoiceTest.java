package com.mchsofts.cultivo;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnswerVoiceTest {
    @Test public void milestonesOnlyOnCorrectAnswers(){
        AnswerVoice voices=new AnswerVoice();
        String right="",wrong="";
        for(int i=1;i<=15;i++){
            String voice=voices.select(i,true);
            if(i==5||i==10||i==15)assertEquals("good",voice);
            else{
                assertTrue(Arrays.asList(AnswerVoice.RIGHT).contains(voice));
                assertNotEquals(right,voice);
                right=voice;
            }
            voice=voices.select(i,false);
            assertTrue(Arrays.asList(AnswerVoice.WRONG).contains(voice));
            assertNotEquals(wrong,voice);
            wrong=voice;
        }
    }
}
