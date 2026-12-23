package local.adbsend;

import android.app.Activity;
import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.SocketException;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.Scanner;

public class MainActivity extends Activity {
    private static final String SERVER = "http://192.168.50.61:43543/";
    private static final String SERVICE = "_adb-tls-connect._tcp";
    private static final int TIMEOUT_MS = 15000;

    private final Handler handler = new Handler();
    private final ArrayDeque<NsdServiceInfo> queue = new ArrayDeque<NsdServiceInfo>();
    private TextView log;
    private NsdManager nsd;
    private NsdManager.DiscoveryListener discovery;
    private boolean resolving;

    private final Runnable timeout = new Runnable() {
        public void run() {
            stopDiscovery();
            say("ERROR: this phone's " + SERVICE + " service was not found. Check that wireless debugging is on and Wi-Fi is connected.");
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        log = new TextView(this);
        int pad = (int) (8 * getResources().getDisplayMetrics().density);
        log.setPadding(pad, pad, pad, pad);
        log.setTextIsSelectable(true);
        setContentView(log);
    }

    @Override
    protected void onStart() {
        super.onStart();
        log.setText("");
        try {
            enableWirelessDebugging();
        } catch (Settings.SettingNotFoundException e) {
            say("ERROR: " + e);
            return;
        } catch (SecurityException e) {
            say("ERROR: " + e.getMessage()
                    + "\n\nTurn on wireless debugging yourself, or run this once:\n"
                    + "adb shell pm grant local.adbsend android.permission.WRITE_SECURE_SETTINGS");
            return;
        }
        discover();
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(timeout);
        stopDiscovery();
    }

    private void enableWirelessDebugging() throws Settings.SettingNotFoundException {
        if (Settings.Global.getInt(getContentResolver(), "adb_wifi_enabled") == 1) return;
        say("Turning on wireless debugging");
        Settings.Global.putInt(getContentResolver(), "adb_wifi_enabled", 1);
    }

    private void discover() {
        say("Looking for the debugging port");
        nsd = (NsdManager) getSystemService(Context.NSD_SERVICE);
        queue.clear();
        resolving = false;
        discovery = new NsdManager.DiscoveryListener() {
            public void onServiceFound(final NsdServiceInfo info) {
                final NsdManager.DiscoveryListener self = this;
                handler.post(new Runnable() {
                    public void run() {
                        if (discovery != self) return;
                        queue.add(info);
                        resolveNext();
                    }
                });
            }

            public void onStartDiscoveryFailed(String type, int code) {
                post("ERROR: discovery failed to start, code " + code);
            }

            public void onStopDiscoveryFailed(String type, int code) {
                post("ERROR: discovery failed to stop, code " + code);
            }

            public void onDiscoveryStarted(String type) {}

            public void onDiscoveryStopped(String type) {}

            public void onServiceLost(NsdServiceInfo info) {}
        };
        nsd.discoverServices(SERVICE, NsdManager.PROTOCOL_DNS_SD, discovery);
        handler.postDelayed(timeout, TIMEOUT_MS);
    }

    // NsdManager can only resolve one service at a time
    private void resolveNext() {
        if (resolving || queue.isEmpty()) return;
        resolving = true;
        final NsdManager.DiscoveryListener current = discovery;
        nsd.resolveService(queue.remove(), new NsdManager.ResolveListener() {
            public void onServiceResolved(final NsdServiceInfo info) {
                handler.post(new Runnable() {
                    public void run() {
                        if (discovery != current) return;
                        resolving = false;
                        try {
                            // skip other devices and stale records of old ports
                            if (isThisPhone(info.getHost()) && isListening(info.getPort())) {
                                handler.removeCallbacks(timeout);
                                stopDiscovery();
                                send(info.getPort());
                                return;
                            }
                        } catch (SocketException e) {
                            say("ERROR: " + e);
                        }
                        resolveNext();
                    }
                });
            }

            public void onResolveFailed(final NsdServiceInfo info, final int code) {
                handler.post(new Runnable() {
                    public void run() {
                        if (discovery != current) return;
                        resolving = false;
                        say("ERROR: resolving " + info.getServiceName() + " failed, code " + code);
                        resolveNext();
                    }
                });
            }
        });
    }

    private static boolean isThisPhone(InetAddress address) throws SocketException {
        return NetworkInterface.getByInetAddress(address) != null;
    }

    private static boolean isListening(int port) {
        try {
            new ServerSocket(port, 1, InetAddress.getByName("127.0.0.1")).close();
            return false;
        } catch (IOException inUse) {
            return true;
        }
    }

    private void stopDiscovery() {
        if (discovery == null) return;
        nsd.stopServiceDiscovery(discovery);
        discovery = null;
    }

    private void send(final int port) {
        say("Port " + port + ", sending to " + SERVER);
        new Thread(new Runnable() {
            public void run() {
                try {
                    HttpURLConnection http = (HttpURLConnection) new URL(SERVER).openConnection();
                    http.setConnectTimeout(TIMEOUT_MS);
                    http.setReadTimeout(TIMEOUT_MS);
                    http.setDoOutput(true);
                    byte[] body = String.valueOf(port).getBytes("UTF-8");
                    OutputStream out = http.getOutputStream();
                    out.write(body);
                    out.close();
                    final int status = http.getResponseCode();
                    InputStream in = status < 400 ? http.getInputStream() : http.getErrorStream();
                    Scanner scanner = new Scanner(in, "UTF-8").useDelimiter("\\A");
                    final String reply = scanner.hasNext() ? scanner.next().trim() : "";
                    scanner.close();
                    handler.post(new Runnable() {
                        public void run() {
                            if (status == 200) {
                                Toast.makeText(MainActivity.this, reply, Toast.LENGTH_LONG).show();
                                finish();
                            } else {
                                say("ERROR: server returned " + status + "\n" + reply);
                            }
                        }
                    });
                } catch (IOException e) {
                    post("ERROR: " + e);
                }
            }
        }).start();
    }

    private void say(String line) {
        log.append(line + "\n");
    }

    private void post(final String line) {
        handler.post(new Runnable() {
            public void run() {
                say(line);
            }
        });
    }
}
