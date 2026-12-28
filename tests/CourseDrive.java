package org.community.falcon;
public class CourseDrive {
    public static void main(String[] args){
        for(int rate:new int[]{30,60}){
            Course course=new Course();
            float x=0,y=10,z=0;
            int count=0;
            while(!course.done() && count<rate*40){
                float[] g=course.target();
                double angle=Math.atan2(g[0]-x,g[2]-z);
                float nx=x+6f/rate*(float)Math.sin(angle);
                float nz=z+6f/rate*(float)Math.cos(angle);
                float ny=y+Math.max(-4f/rate,Math.min(4f/rate,g[1]-y));
                course.move(x,y,z,nx,ny,nz,1000000000L/rate);
                x=nx;y=ny;z=nz;count++;
            }
            if(!course.done())throw new AssertionError();
            System.out.println("PASS scripted route at "+rate+" Hz, "+count+" steps, "+course.passed+" rings");
        }
    }
}
