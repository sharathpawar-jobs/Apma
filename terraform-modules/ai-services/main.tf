# Grants the ECS task role a scoped, least-privilege set of actions across
# Bedrock/Textract/Comprehend/Transcribe. This module is only included at all
# when the assessment recommends at least one of these services (see
# TerraformService) - the specific actions are safe to grant together since
# each is a narrow, read/inference-only permission, not a wildcard.
data "aws_iam_policy_document" "ai_services" {
  statement {
    sid    = "BedrockInvoke"
    effect = "Allow"
    actions = [
      "bedrock:InvokeModel",
      "bedrock:InvokeModelWithResponseStream",
    ]
    resources = ["arn:aws:bedrock:*::foundation-model/*"]
  }

  statement {
    sid    = "TextractDocumentAnalysis"
    effect = "Allow"
    actions = [
      "textract:DetectDocumentText",
      "textract:AnalyzeDocument",
      "textract:StartDocumentAnalysis",
      "textract:GetDocumentAnalysis",
    ]
    resources = ["*"]
  }

  statement {
    sid    = "ComprehendTextAnalysis"
    effect = "Allow"
    actions = [
      "comprehend:DetectSentiment",
      "comprehend:DetectEntities",
      "comprehend:DetectKeyPhrases",
      "comprehend:DetectDominantLanguage",
    ]
    resources = ["*"]
  }

  statement {
    sid    = "TranscribeJobs"
    effect = "Allow"
    actions = [
      "transcribe:StartTranscriptionJob",
      "transcribe:GetTranscriptionJob",
    ]
    resources = ["*"]
  }
}

resource "aws_iam_policy" "ai_services" {
  name   = "${var.project_name}-${var.environment}-ai-services"
  policy = data.aws_iam_policy_document.ai_services.json
}

resource "aws_iam_role_policy_attachment" "ai_services" {
  role       = var.ecs_task_role_name
  policy_arn = aws_iam_policy.ai_services.arn
}
