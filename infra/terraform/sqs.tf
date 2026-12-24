resource "aws_sqs_queue" "request_dlq" {
  name = "video-process-request-dlq"
}

resource "aws_sqs_queue" "request" {
  name = "video-process-request"
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.request_dlq.arn
    maxReceiveCount     = 3
  })
}

resource "aws_sqs_queue" "result" {
  name = "video-process-result"
}
