package com.example.telemetry;

/** Process-local attempt spacing. This is not a statement of service quotas. */
public final class RequestGate {
    private final long[] last=new long[ReadOnlyPolicy.Operation.values().length];
    private final boolean[] used=new boolean[last.length];
    private boolean paused;
    public synchronized long acquire(ReadOnlyPolicy.Operation operation,long nowMillis) {
        if(paused) return -1;
        int i=operation.ordinal();
        long interval=operation==ReadOnlyPolicy.Operation.SMS?60000:operation==ReadOnlyPolicy.Operation.LOGIN?15000:30000;
        long elapsed=nowMillis-last[i];
        if(used[i] && elapsed<interval) return (interval-Math.max(0,elapsed)+999)/1000;
        used[i]=true; last[i]=nowMillis; return 0;
    }
    public synchronized void pause() { paused=true; }
    public synchronized boolean paused() { return paused; }
    public static final class Cooldown extends RuntimeException {
        public final long seconds;
        Cooldown(long seconds) { super("Local request protection"); this.seconds=seconds; }
    }
    public void require(ReadOnlyPolicy.Operation operation,long nowMillis) {
        long wait=acquire(operation,nowMillis);
        if(wait!=0) throw new Cooldown(wait);
    }
}
