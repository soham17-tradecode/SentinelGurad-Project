
from locust import HttpUser, task, between


class SentinelUser(HttpUser):

    wait_time = between(1, 2)

    @task
    def test_auth_api(self):
        self.client.get("/actuator/health")

    @task
    def test_login_endpoint(self):
        self.client.post(
            "/auth/login",
            json={
                "username": "invalid-user",
                "password": "invalid-password"
            }
        )
