package com.mchsofts.cultivo;

import java.util.Random;

final class AnswerVoice {
    static final String[] RIGHT={"googd_answer","sah","jayyid"};
    static final String[] WRONG={"wrongs","wrong_answer"};
    private final Random random=new Random();
    private int lastRight=-1,lastWrong=-1;

    private int next(int count,int previous){
        if(previous<0)return random.nextInt(count);
        return (previous+1+random.nextInt(count-1))%count;
    }

    static boolean milestone(int number){
        return number==5||number==10||number==15;
    }

    String select(int number,boolean correct){
        if(correct){
            if(milestone(number))return "good";
            lastRight=next(RIGHT.length,lastRight);
            return RIGHT[lastRight];
        }
        lastWrong=next(WRONG.length,lastWrong);
        return WRONG[lastWrong];
    }
}
