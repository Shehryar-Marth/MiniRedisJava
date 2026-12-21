import os
import socket
import subprocess
import time
import unittest

class NetworkTests(unittest.TestCase):
    def test_tcp_server(self):
        with socket.socket() as reserve:
            reserve.bind(("127.0.0.1", 0))
            port = reserve.getsockname()[1]
        env = dict(os.environ, MINIREDIS_PORT=str(port))
        server = subprocess.Popen(["java", "MiniRedisServer"], env=env,
                                  stdout=subprocess.DEVNULL, stderr=subprocess.PIPE)
        try:
            deadline = time.monotonic() + 10
            while True:
                if server.poll() is not None:
                    self.fail("Server stopped before accepting connections")
                try:
                    first = socket.create_connection(("127.0.0.1", port), timeout=1)
                    break
                except OSError:
                    if time.monotonic() >= deadline:
                        raise
                    time.sleep(0.1)
            with first, socket.create_connection(("127.0.0.1", port), timeout=2) as second:
                with first.makefile("rwb") as a, second.makefile("rwb") as b:
                    def command(stream, text):
                        stream.write((text + "\n").encode())
                        stream.flush()
                        return stream.readline().decode().rstrip("\n")
                    self.assertEqual(command(a, "PING"), "PONG")
                    self.assertEqual(command(a, "SET test hello world"), "OK")
                    self.assertEqual(command(b, "GET test"), "hello world")
                    self.assertEqual(command(a, "INCR count"), "1")
                    self.assertEqual(command(b, "INCR count"), "2")
                    self.assertEqual(command(b, "DEL test"), "1")
                    self.assertEqual(command(a, "GET test"), "(nil)")
                    self.assertEqual(command(a, "QUIT"), "BYE")
                    self.assertEqual(a.readline(), b"")
        finally:
            server.terminate()
            try:
                server.wait(timeout=5)
            except subprocess.TimeoutExpired:
                server.kill()
                server.wait()
            server.stderr.close()

if __name__ == "__main__":
    unittest.main()
