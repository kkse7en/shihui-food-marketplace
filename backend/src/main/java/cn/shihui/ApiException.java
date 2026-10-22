package cn.shihui;

class ApiException extends RuntimeException {
  final int status;
  final String code;

  ApiException(int status, String message) {
    this(status, message, "BUSINESS_ERROR");
  }

  ApiException(int status, String message, String code) {
    super(message);
    this.status = status;
    this.code = code;
  }

  static ApiException missing() {
    return new ApiException(404, "记录不存在或无权访问");
  }
}
