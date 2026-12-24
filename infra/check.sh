#!/bin/sh
set -eu

docker compose exec -T postgres sh -ec 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT 1"'
docker compose exec -T mailpit /mailpit readyz
docker compose exec -T localstack python - <<'PY'
import json
import boto3

endpoint = 'http://localhost:4566'
boto3.client('s3', endpoint_url=endpoint).head_bucket(Bucket='fiapx-videos')
sqs = boto3.client('sqs', endpoint_url=endpoint)

def attributes(queue):
    url = sqs.get_queue_url(QueueName=queue)['QueueUrl']
    return sqs.get_queue_attributes(QueueUrl=url, AttributeNames=['All'])['Attributes']

attributes('video-process-result')
dlq = attributes('video-process-request-dlq')
request = attributes('video-process-request')
policy = json.loads(request['RedrivePolicy'])
assert policy['deadLetterTargetArn'] == dlq['QueueArn'], policy
assert int(policy['maxReceiveCount']) == 3, policy
print('OK: bucket, filas e redrive para a DLQ após 3 tentativas')
PY
