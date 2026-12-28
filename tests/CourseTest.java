package org.community.falcon;
public class CourseTest {
    public static void main(String[] args){
        Course c=new Course();
        assert !c.move(3,10,14,3,10,16,10);
        assert !c.move(0,13,16,0,13,14,10);
        assert !c.move(0,10,14,0,10,14,10);
        assert c.move(-3,10,16,3,10,14,10);
        while(!c.done()){
            float[] g=c.target();
            assert c.move(g[0],g[1],g[2]-1,g[0],g[1],g[2],10);
        }
        assert c.passed==8 && c.elapsed==110;
        assert !c.move(0,10,0,0,10,16,10);
        System.out.println("PASS 8 gates, misses, reverse crossing, interpolation, finish and timing");
    }
}
