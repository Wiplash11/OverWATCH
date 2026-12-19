package ch.signalintel.mobile;
public final class SignalMathTest {
    private static void check(boolean success){if(!success)throw new AssertionError();}
    public static void main(String[] args){
        check(SignalMath.fresh(16000,1000));check(!SignalMath.fresh(16001,1000));
        check(!SignalMath.fresh(5,6));check(!SignalMath.fresh(5,-1));
        check(SignalMath.cn0Bar(42.4f)==42);check(SignalMath.cn0Bar(99)==60);
        check(SignalMath.cn0Bar(Float.NaN)==0);check(SignalMath.cn0Bar(-1)==0);
        check(SignalMath.cn0Label(42.5f).equals("42,5"));
        check(SignalMath.cn0Label(Float.NaN).equals("—"));
        check(SignalMath.clean("foo\nbar").equals("foo bar"));
        check(SignalMath.clean(null).equals("Unbekannt"));
        check(SignalMath.clean("  ").equals("Unbekannt"));
        System.out.println("SignalMath: all tests passed");
    }
}
