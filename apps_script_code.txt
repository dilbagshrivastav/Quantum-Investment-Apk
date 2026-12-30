function menuInitSheets() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  ensureAll7SheetsExist(ss);
  ss.toast("All Quantum Investment sheets are ready.", "Quantum Investment", 5);
}

function onOpen() {
  SpreadsheetApp.getUi().createMenu("Quantum Investment")
    .addItem("Set / Change Admin Login", "setQuantumAdminCredentials")
    .addItem("Create / Verify All 7 Tabs", "menuInitSheets")
    .addItem("Calculate ₹500 Plan Referral Commission", "backfill500PlanReferralCommissions")
    .addToUi();
}

function doGet(e) {
  try {
    var ss = SpreadsheetApp.getActiveSpreadsheet();

    // All privileged reads and writes must use POST with a server-issued admin session.
    if (e && e.parameter && (e.parameter.data || e.parameter.action)) {
      return jsonResponse({status:"ERROR", code:"POST_REQUIRED", message:"Use the authenticated POST endpoint."});
    }

    return ContentService.createTextOutput(JSON.stringify({
      status: "SUCCESS",
      message: "Google Apps Script Backend Active and Ready!"
    })).setMimeType(ContentService.MimeType.JSON);

  } catch (err) {
    return ContentService.createTextOutput(JSON.stringify({
      status: "ERROR",
      message: err.toString()
    })).setMimeType(ContentService.MimeType.JSON);
  }
}

function doPost(e) {
  try {
    var rawData = e && e.postData && e.postData.contents ? e.postData.contents : "";
    if (!rawData && e && e.parameter && e.parameter.data) rawData = e.parameter.data;
    if (!rawData) return jsonResponse({status:"ERROR", message:"No request payload provided."});

    var request = JSON.parse(rawData);
    if (request.action === "AUTH_MEMBER") return authenticateMember(request);
    if (request.action === "CHANGE_MEMBER_PIN") return changeMemberPin(request);
    if (request.action === "AUTH_ADMIN") return authenticateAdmin(request);
    if (request.action === "SUBMIT_REGISTRATION") return submitRegistration_(request);
    if (request.action === "PLANNER_GET_DATA" || request.action === "PLANNER_SAVE_DATA") return handleMemberPlannerRequest(request);
    if (request.action === "HEALTH_GET_DATA" || request.action === "HEALTH_SAVE_PROFILE" || request.action === "HEALTH_SAVE_ENTRY" || request.action === "HEALTH_DELETE_ENTRY" || request.action === "HEALTH_TRACK_USAGE" || request.action === "HEALTH_SAVE_AI_REPORT" || request.action === "UPDATE_MEMBER_PHOTO") return handleMemberHealthRequest(request);
    if (request.action === "HEALTH_ADMIN_OVERVIEW" || request.action === "HEALTH_ADMIN_MEMBER_REPORT") {
      if (!isValidAdminSession(request.sessionToken)) return jsonResponse({status:"ERROR", code:"AUTH_REQUIRED", message:"Administrator sign-in required."});
      return handleAdminHealthRequest(request);
    }
    // Every administrative read/write below this point requires a valid server session.
    if (!isValidAdminSession(request.sessionToken)) {
      return jsonResponse({status:"ERROR", code:"AUTH_REQUIRED", message:"Administrator sign-in required."});
    }
    if (request.action === "CREATE_REGISTRATION_INVITE") return createRegistrationInvite_(request);
    if (request.action === "GET_PENDING_REGISTRATIONS") return getPendingRegistrations_(request);
    if (request.action === "APPROVE_REGISTRATION") return reviewRegistration_(request, true);
    if (request.action === "REJECT_REGISTRATION") return reviewRegistration_(request, false);
    if (request.action === "LOGOUT_ADMIN") {
      CacheService.getScriptCache().remove("qi_admin_session_" + String(request.sessionToken || ""));
      PropertiesService.getScriptProperties().deleteProperty("QI_ADMIN_SESSION_" + String(request.sessionToken || ""));
      return jsonResponse({status:"SUCCESS", message:"Admin session closed."});
    }
    if (request.action === "UPSERT_WINNER") return upsertWinnerRecord(request);
    if (request.action === "UPSERT_SCHEME") return upsertSchemeRecord(request);
    if (request.action === "SAVE_TRADING_TRADE") return saveTradingTrade(request);
    if (request.action === "RECORD_SCHEME_COMMISSION") return recordSchemeCommission(request);
    if (request.action === "PAY_SCHEME_COMMISSION") return paySchemeCommission(request);
    if (request.action === "PAY_TRADING_COMMISSION") return payTradingCommission(request);
    if (request.action === "GET_ALL_DATA") return jsonResponse(getAllDataForAdmin(SpreadsheetApp.getActiveSpreadsheet()));
    if (request.action === "INIT_ALL_SHEETS") {
      ensureAll7SheetsExist(SpreadsheetApp.getActiveSpreadsheet());
      return jsonResponse({status:"SUCCESS", message:"All Quantum Investment sheets created and verified successfully."});
    }
    if (request.action === "UPDATE_ADMIN_CREDENTIALS") return updateAdminCredentials(request);
    if (request.action === "DELETE_MEMBER") return deleteMemberFromSheets(request);
    if (request.action === "DELETE_RECORD") return deleteSheetRecord(request);
    delete request.sessionToken;
    return processSyncData(SpreadsheetApp.getActiveSpreadsheet(), JSON.stringify(request));
  } catch (err) {
    return jsonResponse({status:"ERROR", message:String(err)});
  }
}

function jsonResponse(value) {
  return ContentService.createTextOutput(JSON.stringify(value))
    .setMimeType(ContentService.MimeType.JSON);
}

function setQuantumAdminCredentials() {
  var ui = SpreadsheetApp.getUi();
  var userPrompt = ui.prompt("Quantum Investment Admin", "Enter a new admin username:", ui.ButtonSet.OK_CANCEL);
  if (userPrompt.getSelectedButton() !== ui.Button.OK) return;
  var username = String(userPrompt.getResponseText() || "").trim();
  if (username.length < 3) {
    ui.alert("Username must contain at least 3 characters.");
    return;
  }
  var passPrompt = ui.prompt("Quantum Investment Admin", "Enter a strong admin password (at least 10 characters):", ui.ButtonSet.OK_CANCEL);
  if (passPrompt.getSelectedButton() !== ui.Button.OK) return;
  var password = String(passPrompt.getResponseText() || "");
  if (password.length < 10) {
    ui.alert("Password must contain at least 10 characters.");
    return;
  }
  var salt = Utilities.getUuid();
  var digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + ":" + password, Utilities.Charset.UTF_8);
  PropertiesService.getScriptProperties().setProperties({
    QI_ADMIN_USERNAME: username,
    QI_ADMIN_SALT: salt,
    QI_ADMIN_HASH: Utilities.base64Encode(digest)
  }, true);
  ui.alert("Admin login saved securely in Apps Script properties. The password is not stored in plain text.");
}

function authenticateAdmin(request) {
  var username = String(request.username || "").trim();
  var password = String(request.password || "");
  var props = PropertiesService.getScriptProperties();
  var savedUser = props.getProperty("QI_ADMIN_USERNAME") || "";
  var salt = props.getProperty("QI_ADMIN_SALT") || "";
  var savedHash = props.getProperty("QI_ADMIN_HASH") || "";
  if (!savedUser || !salt || !savedHash) {
    return jsonResponse({status:"ERROR", message:"Admin login is not configured. Run 'Set Admin Login' from the Quantum Investment menu in Apps Script."});
  }
  var cache = CacheService.getScriptCache();
  var key = "admin_login_" + Utilities.base64EncodeWebSafe(Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, savedUser.toLowerCase())).substring(0, 40);
  var attempts = Number(cache.get(key) || "0");
  if (attempts >= 5) return jsonResponse({status:"ERROR", message:"Too many admin login attempts. Try again in 15 minutes."});
  var digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + ":" + password, Utilities.Charset.UTF_8);
  var suppliedHash = Utilities.base64Encode(digest);
  if (!username || username.toLowerCase() !== savedUser.toLowerCase() || suppliedHash !== savedHash) {
    cache.put(key, String(attempts + 1), 900);
    return jsonResponse({status:"ERROR", message:"Invalid administrator username or password."});
  }
  cache.remove(key);
  var token = Utilities.getUuid() + Utilities.getUuid();
  // Persist the opaque session token server-side for 30 days; app stores token, never password.
  PropertiesService.getScriptProperties().setProperty("QI_ADMIN_SESSION_" + token, String(Date.now() + 30 * 24 * 60 * 60 * 1000));
  cache.put("qi_admin_session_" + token, "ADMIN", 21600);
  return jsonResponse({status:"SUCCESS", authenticated:true, sessionToken:token, username:savedUser});
}

function isValidAdminSession(token) {
  if (!token || String(token).length < 32) return false;
  var key = "QI_ADMIN_SESSION_" + String(token);
  var expiry = Number(PropertiesService.getScriptProperties().getProperty(key) || "0");
  if (expiry > Date.now()) return true;
  if (expiry > 0) PropertiesService.getScriptProperties().deleteProperty(key);
  return false;
}

function deleteSheetRecord(request) {
  var type = String(request.recordType || "").trim().toUpperCase();
  var recordId = String(request.recordId || "").trim();
  if (!type || !recordId) return jsonResponse({status:"ERROR", message:"Record type and ID are required."});
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  ensureAll7SheetsExist(ss);
  var sheetName = "";
  var column = 1;
  if (type === "PLAN") {
    deleteRowsMatchingValue(ss.getSheetByName("Payments"), 2, recordId);
    sheetName = "Plans";
  } else if (type === "PAYMENT") {
    sheetName = "Payments";
  } else if (type === "ASSET") {
    sheetName = "Assets";
  } else if (type === "SIP") {
    sheetName = "SIP_Transactions";
  } else if (type === "WINNER") {
    sheetName = "Winners";
    column = 3;
  } else if (type === "SCHEME") {
    sheetName = "Schemes";
    column = 1;
  } else if (type === "ANNOUNCEMENT") {
    sheetName = "Announcements";
  } else {
    return jsonResponse({status:"ERROR", message:"Unsupported record type."});
  }
  var sheet = ss.getSheetByName(sheetName);
  if (!sheet || sheet.getLastRow() < 2) return jsonResponse({status:"ERROR", message:"Record was not found."});
  var values = sheet.getRange(2, column, sheet.getLastRow() - 1, 1).getValues();
  var deleted = 0;
  for (var i = values.length - 1; i >= 0; i--) {
    if (String(values[i][0] || "").trim().toLowerCase() === recordId.toLowerCase()) {
      sheet.deleteRow(i + 2);
      deleted++;
    }
  }
  if (deleted === 0) return jsonResponse({status:"ERROR", message:"Record was not found."});
  return jsonResponse({status:"SUCCESS", message:type + " record deleted from Google Sheet."});
}

function upsertWinnerRecord(request) {
  ensureAll7SheetsExist(SpreadsheetApp.getActiveSpreadsheet());
  var w = request.winner || {};
  var memberId = String(w.memberId || "").trim();
  var name = String(w.name || "").trim();
  var monthName = String(w.monthName || "").trim();
  var prizeAmount = String(w.prizeAmount || "").trim();
  var dateAnnounced = String(w.dateAnnounced || "").trim();
  var remarks = String(w.remarks || "").trim();
  if (!memberId || !name || !monthName || !prizeAmount) {
    return jsonResponse({status:"ERROR", message:"Member ID, winner name, draw/month and prize amount are required."});
  }
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Winners");
  if (!sheet) return jsonResponse({status:"ERROR", message:"Winners sheet is missing. Initialize sheets first."});
  var rows = sheet.getDataRange().getValues();
  var targetRow = -1;
  var originalMonth = String(request.originalMonthName || "").trim();
  for (var i = rows.length - 1; i >= 1; i--) {
    var existingMonth = String(rows[i][2] || "").trim();
    if (existingMonth.toLowerCase() === monthName.toLowerCase()) targetRow = i + 1;
    if (originalMonth && originalMonth.toLowerCase() !== monthName.toLowerCase() && existingMonth.toLowerCase() === originalMonth.toLowerCase()) {
      sheet.deleteRow(i + 1);
      if (targetRow > i + 1) targetRow--;
    }
  }
  if (request.setActive === true) {
    var currentRows = sheet.getDataRange().getValues();
    for (var j = 1; j < currentRows.length; j++) sheet.getRange(j + 1, 7).setValue(false);
  }
  var row = [memberId, name, monthName, prizeAmount, dateAnnounced || new Date().toLocaleDateString("en-GB"), remarks, request.setActive === false ? "FALSE" : "TRUE"];
  if (targetRow > 0) sheet.getRange(targetRow, 1, 1, row.length).setValues([row]);
  else sheet.appendRow(row);
  return jsonResponse({status:"SUCCESS", message:"Winner saved to Google Sheet."});
}

function upsertSchemeRecord(request) {
  ensureAll7SheetsExist(SpreadsheetApp.getActiveSpreadsheet());
  var item = request.scheme || {};
  var schemeId = String(item.schemeId || "").trim();
  var name = String(item.name || "").trim();
  var monthlyAmount = Number(item.monthlyAmount);
  var durationMonths = Number(item.durationMonths);
  var expectedReturn = Number(item.expectedReturn || 0);
  var description = String(item.description || "").trim();
  var status = String(item.status || "Active").trim();
  if (!name || !isFinite(monthlyAmount) || monthlyAmount <= 0 || !isFinite(durationMonths) || durationMonths < 1 || durationMonths > 600 || !isFinite(expectedReturn) || expectedReturn < 0 || expectedReturn > 1000) {
    return jsonResponse({status:"ERROR", message:"Enter a scheme name, valid monthly amount, duration (1-600 months) and expected return (0-1000%)."});
  }
  if (!schemeId) schemeId = "SCH_" + Utilities.getUuid();
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Schemes");
  if (!sheet) return jsonResponse({status:"ERROR", message:"Schemes sheet is missing. Initialize sheets first."});
  var rows = sheet.getDataRange().getValues();
  var targetRow = -1;
  for (var i = 1; i < rows.length; i++) {
    if (String(rows[i][0] || "").trim() === schemeId) { targetRow = i + 1; break; }
  }
  var created = targetRow > 0 ? (rows[targetRow - 1][7] || "") : new Date().toLocaleDateString("en-GB");
  var values = [schemeId, name, monthlyAmount, durationMonths, expectedReturn, description, status, created];
  if (targetRow > 0) sheet.getRange(targetRow, 1, 1, values.length).setValues([values]);
  else sheet.appendRow(values);
  return jsonResponse({status:"SUCCESS", message:"Scheme saved to Google Sheet.", schemeId:schemeId});
}

function deleteMemberFromSheets(request) {
  var memberId = String(request.memberId || "").trim();
  if (!memberId || memberId.toUpperCase() === "ADMIN001") {
    return jsonResponse({status:"ERROR", message:"A valid member ID is required."});
  }
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  ensureAll7SheetsExist(ss);
  var memberSheet = ss.getSheetByName("Members");
  var memberValues = memberSheet.getDataRange().getValues();
  var idCol = findHeaderIndex(memberValues[0], ["memberid", "id", "memberno", "sno", "serial"], 0) + 1;
  var memberRow = -1;
  for (var i = 1; i < memberValues.length; i++) {
    if (String(memberValues[i][idCol - 1] || "").trim().toLowerCase() === memberId.toLowerCase()) {
      memberRow = i + 1;
      break;
    }
  }
  if (memberRow < 0) return jsonResponse({status:"ERROR", message:"Member was not found in Google Sheet."});

  deleteRowsMatchingValue(ss.getSheetByName("Payments"), 3, memberId);
  deleteRowsMatchingValue(ss.getSheetByName("Plans"), 2, memberId);
  deleteRowsMatchingValue(ss.getSheetByName("SIP_Transactions"), 2, memberId);
  memberSheet.deleteRow(memberRow);
  return jsonResponse({status:"SUCCESS", message:"Member and associated sheet records deleted."});
}

function deleteRowsMatchingValue(sheet, columnNumber, targetValue) {
  if (!sheet || sheet.getLastRow() < 2) return;
  var values = sheet.getRange(2, columnNumber, sheet.getLastRow() - 1, 1).getValues();
  for (var i = values.length - 1; i >= 0; i--) {
    if (String(values[i][0] || "").trim().toLowerCase() === String(targetValue).trim().toLowerCase()) {
      sheet.deleteRow(i + 2);
    }
  }
}

function updateAdminCredentials(request) {
  var username = String(request.username || "").trim();
  var password = String(request.password || "");
  if (username.length < 3 || password.length < 10) {
    return jsonResponse({status:"ERROR", message:"Admin username must be 3+ characters and password must be 10+ characters."});
  }
  var salt = Utilities.getUuid();
  var digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, salt + ":" + password, Utilities.Charset.UTF_8);
  PropertiesService.getScriptProperties().setProperties({
    QI_ADMIN_USERNAME: username,
    QI_ADMIN_SALT: salt,
    QI_ADMIN_HASH: Utilities.base64Encode(digest)
  }, true);
  CacheService.getScriptCache().remove("qi_admin_session_" + String(request.sessionToken || ""));
  PropertiesService.getScriptProperties().deleteProperty("QI_ADMIN_SESSION_" + String(request.sessionToken || ""));
  return jsonResponse({status:"SUCCESS", message:"Admin credentials updated."});
}

function getAllDataForAdmin(ss) {
  ensureAll7SheetsExist(ss);

      var mSheet = ss.getSheetByName("Members");
      var mData = mSheet ? mSheet.getDataRange().getValues() : [];
      var mList = [];
      if (mData.length > 1) {
        var mHeaders = mData[0];
        var idIdx = findHeaderIndex(mHeaders, ["memberid", "id", "memberno", "sno", "serial", "सदस्यid", "सदस्यकोड", "क्र"], 0);
        var nameIdx = findHeaderIndex(mHeaders, ["name", "membername", "customername", "नाम", "सदस्यनाम"], 1);
        var mobIdx = findHeaderIndex(mHeaders, ["mobile", "phone", "contact", "mobileno", "फोन", "मोबाइल"], 2);
        var spIdx = findHeaderIndex(mHeaders, ["sponsorid", "referralid", "sponsor", "referral", "refral", "स्पॉन्सर", "रेफरल"], 3);
        var dateIdx = findHeaderIndex(mHeaders, ["joiningdate", "date", "दिनांक", "तारीख"], 4);
        var pinIdx = findHeaderIndex(mHeaders, ["passwordpin", "password", "pin", "पासवर्ड", "पिन"], 5);
        var statIdx = findHeaderIndex(mHeaders, ["status", "स्थिति"], 6);
        var photoIdx = findHeaderIndex(mHeaders, ["photo", "photouri", "profilepic", "image", "avatar", "फोटो", "पिक"], 7);

        for (var i = 1; i < mData.length; i++) {
          var row = mData[i];
          var mId = String(row[idIdx] !== undefined ? row[idIdx] : "").trim();
          if (mId) {
            mList.push({
              memberId: mId,
              name: String(row[nameIdx] !== undefined ? row[nameIdx] : "").trim(),
              mobile: String(row[mobIdx] !== undefined ? row[mobIdx] : "").trim(),
              sponsorId: String(row[spIdx] !== undefined ? row[spIdx] : "").trim(),
              joiningDate: String(row[dateIdx] !== undefined ? row[dateIdx] : "").trim(),
              status: String(row[statIdx] !== undefined ? row[statIdx] : "Active").trim(),
              photoUri: String(row[photoIdx] !== undefined ? row[photoIdx] : "").trim()
            });
          }
        }
      }

      var pSheet = ss.getSheetByName("Plans");
      var pData = pSheet ? pSheet.getDataRange().getValues() : [];
      var pList = [];
      if (pData.length > 1) {
        for (var j = 1; j < pData.length; j++) {
          if (pData[j][0] || pData[j][1]) {
            pList.push({
              planId: pData[j][0] || ("PLAN_" + j),
              memberId: pData[j][1] || "",
              planNumber: pData[j][2] || 1,
              monthlyAmount: pData[j][3] || 500,
              durationMonths: pData[j][4] || 24,
              startDate: pData[j][5] || "",
              expectedCompletionDate: pData[j][6] || "",
              status: pData[j][7] || "Active"
            });
          }
        }
      }

      var paySheet = ss.getSheetByName("Payments");
      var payData = paySheet ? paySheet.getDataRange().getValues() : [];
      var payList = [];
      if (payData.length > 1) {
        for (var k = 1; k < payData.length; k++) {
          if (payData[k][0] || payData[k][2]) {
            payList.push({
              installmentId: payData[k][0] || ("INST_" + k),
              planId: payData[k][1] || "",
              memberId: payData[k][2] || "",
              monthNumber: payData[k][3] || 1,
              dueDate: payData[k][4] || "",
              amount: payData[k][5] || 500,
              status: payData[k][6] || "Pending",
              paymentDate: payData[k][7] || "",
              transactionNumber: payData[k][8] || "",
              remarks: payData[k][9] || ""
            });
          }
        }
      }

      var wSheet = ss.getSheetByName("Winners");
      var wData = wSheet ? wSheet.getDataRange().getValues() : [];
      var wList = [];
      if (wData.length > 1) {
        for (var l = 1; l < wData.length; l++) {
          if (wData[l][0] || wData[l][1]) {
            wList.push({
              memberId: wData[l][0] || "",
              name: wData[l][1] || "",
              monthName: wData[l][2] || "",
              prizeAmount: wData[l][3] || "₹12,000",
              dateAnnounced: wData[l][4] || "",
              remarks: wData[l][5] || "",
              isActive: String(wData[l][6]).toLowerCase() === "true"
            });
          }
        }
      }

      var aSheet = ss.getSheetByName("Announcements");
      var aData = aSheet ? aSheet.getDataRange().getValues() : [];
      var aList = [];
      if (aData.length > 1) {
        for (var m = 1; m < aData.length; m++) {
          if (aData[m][0] || aData[m][1]) {
            aList.push({
              id: aData[m][0] || ("ANN_" + m),
              title: aData[m][1] || "",
              message: aData[m][2] || "",
              datePosted: aData[m][3] || "",
              category: aData[m][4] || "Notice",
              isActive: String(aData[m][5]).toLowerCase() !== "false",
              mustAcknowledgeOnLogin: String(aData[m][6]).toLowerCase() === "true",
              author: aData[m][7] || "Admin"
            });
          }
        }
      }

      var astSheet = ss.getSheetByName("Assets");
      var astData = astSheet ? astSheet.getDataRange().getValues() : [];
      var astList = [];
      if (astData.length > 1) {
        for (var n = 1; n < astData.length; n++) {
          if (astData[n][0] || astData[n][1]) {
            astList.push({
              assetId: astData[n][0] || "",
              assetName: astData[n][1] || "",
              category: astData[n][2] || "",
              livePrice: astData[n][3] || 0.0,
              googleFinanceFormula: astData[n][4] || "",
              tickerSymbol: astData[n][5] || "",
              lastUpdated: astData[n][6] || ""
            });
          }
        }
      }

      var sipSheet = ss.getSheetByName("SIP_Transactions");
      var sipData = sipSheet ? sipSheet.getDataRange().getValues() : [];
      var sipList = [];
      if (sipData.length > 1) {
        for (var s = 1; s < sipData.length; s++) {
          if (sipData[s][0] || sipData[s][1]) {
            sipList.push({
              transactionId: sipData[s][0] || ("SIP_" + s),
              memberId: sipData[s][1] || "",
              assetId: sipData[s][2] || "",
              type: sipData[s][3] || "BUY",
              amount: sipData[s][4] || 0.0,
              units: sipData[s][5] || 0.0,
              date: sipData[s][6] || "",
              remarks: sipData[s][7] || ""
            });
          }
        }
      }
      return {
        status: "SUCCESS",
        members: mList,
        plans: pList,
        payments: payList,
        installments: payList,
        winners: wList,
        announcements: aList,
        assets: astList,
        sip_transactions: sipList,
        schemes: getSchemeList(ss),
        tradingTrades: getTradingTradeList(ss),
        tradingCommissions: getTradingCommissionList(ss),
                    schemeCommissions: getSchemeCommissionList(ss)
      };
}

function changeMemberPin(request) {
  var memberId = String(request.memberId || "").trim();
  var currentPin = String(request.currentPin || "").trim();
  var newPin = String(request.newPin || "").trim();
  if (!memberId || !currentPin || newPin.length < 4) {
    return jsonResponse({status:"ERROR", message:"Member ID, current PIN and a new PIN of at least 4 characters are required."});
  }
  var cache = CacheService.getScriptCache();
  var key = "member_pin_change_" + Utilities.base64EncodeWebSafe(
    Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, memberId.toLowerCase())
  ).substring(0, 40);
  var attempts = Number(cache.get(key) || "0");
  if (attempts >= 5) return jsonResponse({status:"ERROR", message:"Too many PIN change attempts. Try again in 15 minutes."});

  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Members");
  var values = sheet.getDataRange().getValues();
  if (values.length < 2) return jsonResponse({status:"ERROR", message:"Member account not found."});
  var headers = values[0];
  var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno", "sno", "serial"], 0);
  var pinIdx = findHeaderIndex(headers, ["passwordpin", "password", "pin"], 5);
  for (var i = 1; i < values.length; i++) {
    if (String(values[i][idIdx] || "").trim().toLowerCase() === memberId.toLowerCase()) {
      if (String(values[i][pinIdx] || "").trim() !== currentPin) {
        cache.put(key, String(attempts + 1), 900);
        return jsonResponse({status:"ERROR", message:"Current PIN is incorrect."});
      }
      sheet.getRange(i + 1, pinIdx + 1).setValue(newPin);
      cache.remove(key);
      return jsonResponse({status:"SUCCESS", message:"Member PIN updated successfully."});
    }
  }
  cache.put(key, String(attempts + 1), 900);
  return jsonResponse({status:"ERROR", message:"Member account not found or current PIN is incorrect."});
}

function authenticateMember(request) {
  var identifier = String(request.identifier || "").trim().toLowerCase();
  var pin = String(request.pin || "").trim();
  if (!identifier || pin.length < 4) {
    return jsonResponse({status:"ERROR", message:"A valid Member ID and PIN of at least 4 characters are required."});
  }

  var cache = CacheService.getScriptCache();
  var throttleKey = "member_login_" + Utilities.base64EncodeWebSafe(
    Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, identifier)
  ).substring(0, 40);
  var attempts = Number(cache.get(throttleKey) || "0");
  if (attempts >= 5) {
    return jsonResponse({status:"ERROR", message:"Too many attempts. Please try again after 15 minutes."});
  }

  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheet = ss.getSheetByName("Members");
  // Display values preserve IDs and PINs with leading zeroes and formatted numeric cells.
  var values = sheet.getDataRange().getDisplayValues();
  if (values.length < 2) {
    cache.put(throttleKey, String(attempts + 1), 900);
    return jsonResponse({status:"ERROR", message:"Account not found or PIN incorrect."});
  }

  var headers = values[0];
  var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno", "sno", "serial", "सदस्यid", "सदस्यकोड", "क्र"], 0);
  var nameIdx = findHeaderIndex(headers, ["name", "membername", "customername", "नाम", "सदस्यनाम"], 1);
  var mobIdx = findHeaderIndex(headers, ["mobile", "phone", "contact", "mobileno", "फोन", "मोबाइल"], 2);
  var pinIdx = findHeaderIndex(headers, ["passwordpin", "password", "pin", "पासवर्ड", "पिन"], 5);
  var statusIdx = findHeaderIndex(headers, ["status", "स्थिति"], 6);
  var photoIdx = findHeaderIndex(headers, ["photo", "photouri", "profilepic", "image", "avatar", "फोटो", "पिक"], 7);
  var matched = null;

  for (var i = 1; i < values.length; i++) {
    var row = values[i];
    var memberId = String(row[idIdx] || "").trim();
    var name = String(row[nameIdx] || "").trim();
    var mobile = String(row[mobIdx] || "").replace(/\s/g, "");
    var status = String(row[statusIdx] || "Active").trim().toLowerCase();
    var mobileDigits = String(row[mobIdx] || "").replace(/\D/g, "");
    var identifierDigits = identifier.replace(/\D/g, "");
    var normalizeMemberId = function(value) {
      return String(value || "").toLowerCase().replace(/[\s\u00a0-]+/g, "").replace(/^qi/i, "");
    };
    var idMatch = normalizeMemberId(identifier) === normalizeMemberId(memberId) &&
      normalizeMemberId(memberId) !== "admin001";
    var mobileMatch = identifierDigits.length >= 10 && mobileDigits.length >= 10 &&
      identifierDigits.slice(-10) === mobileDigits.slice(-10);
    var normalizedIdentifierName = identifier.replace(/\s+/g, " ").trim();
    var normalizedMemberName = name.toLowerCase().replace(/\s+/g, " ").trim();
    var nameMatch = normalizedIdentifierName === normalizedMemberName && name.length > 0;
    if ((idMatch || mobileMatch || nameMatch) &&
        String(row[pinIdx] || "").trim() === pin &&
        status !== "inactive" && status !== "blocked") {
      if (matched) {
        cache.put(throttleKey, String(attempts + 1), 900);
        return jsonResponse({status:"ERROR", code:"AMBIGUOUS_NAME", message:"This name matches more than one member. Please use your Member ID or registered mobile number."});
      }
      matched = {
        memberId: memberId,
        name: name,
        mobile: String(row[mobIdx] || "").trim(),
        sponsorId: String(row[findHeaderIndex(headers, ["sponsorid", "referralid", "sponsor", "referral", "refral", "स्पॉन्सर", "रेफरल"], 3)] || "").trim(),
        joiningDate: String(row[findHeaderIndex(headers, ["joiningdate", "date", "दिनांक", "तारीख"], 4)] || "").trim(),
        status: String(row[statusIdx] || "Active").trim(),
        photoUri: String(row[photoIdx] || "").trim()
      };
    }
  }

  if (!matched) {
    cache.put(throttleKey, String(attempts + 1), 900);
    return jsonResponse({status:"ERROR", message:"Account not found or PIN incorrect."});
  }
  cache.remove(throttleKey);

  // Return only the authenticated member's records. Never return the PIN.
  var plans = [];
  var planSheet = ss.getSheetByName("Plans");
  var planRows = planSheet.getDataRange().getValues();
  for (var p = 1; p < planRows.length; p++) {
    if (String(planRows[p][1] || "").trim() === matched.memberId) {
      plans.push({
        planId: planRows[p][0], memberId: planRows[p][1], planNumber: planRows[p][2],
        monthlyAmount: planRows[p][3], durationMonths: planRows[p][4],
        startDate: planRows[p][5], expectedCompletionDate: planRows[p][6], status: planRows[p][7]
      });
    }
  }

  var planIds = {};
  plans.forEach(function(plan) { planIds[String(plan.planId)] = true; });
  var payments = [];
  var paymentSheet = ss.getSheetByName("Payments");
  var paymentRows = paymentSheet.getDataRange().getValues();
  for (var q = 1; q < paymentRows.length; q++) {
    var paymentMember = String(paymentRows[q][2] || "").trim();
    var paymentPlan = String(paymentRows[q][1] || "").trim();
    if (paymentMember === matched.memberId && planIds[paymentPlan]) {
      payments.push({
        installmentId: paymentRows[q][0], planId: paymentRows[q][1], memberId: paymentRows[q][2],
        monthNumber: paymentRows[q][3], dueDate: paymentRows[q][4], amount: paymentRows[q][5],
        status: paymentRows[q][6], paymentDate: paymentRows[q][7],
        transactionNumber: paymentRows[q][8], remarks: paymentRows[q][9]
      });
    }
  }

  // Return only basic, non-sensitive identity fields for this member's 3-level downline.
  var downlineMembers = [];
  var sponsorIdxForDownline = findHeaderIndex(headers, ["sponsorid", "referralid", "sponsor", "referral", "refral"], 3);
  var nameIdxForDownline = findHeaderIndex(headers, ["name", "membername", "customername"], 1);
  var dateIdxForDownline = findHeaderIndex(headers, ["joiningdate", "date"], 4);
  var seenDownline = {};
  var normalizeDownlineId = function(value) { return String(value || "").toLowerCase().replace(/[\s\u00a0-]+/g, "").replace(/^qi/i, ""); };
  var normalizeDownlineName = function(value) { return String(value || "").toLowerCase().replace(/\s+/g, " ").trim(); };
  var normalizeDownlinePhone = function(value) { return String(value || "").replace(/\D/g, "").slice(-10); };
  var parentKeys = [{
    id: normalizeDownlineId(matched.memberId),
    name: normalizeDownlineName(matched.name),
    phone: normalizeDownlinePhone(matched.mobile)
  }];
  for (var levelNo = 1; levelNo <= 3; levelNo++) {
    var nextParentKeys = [];
    for (var di = 1; di < values.length; di++) {
      var downId = String(values[di][idIdx] || "").trim();
      var normalizedDownId = normalizeDownlineId(downId);
      var sponsorRaw = String(values[di][sponsorIdxForDownline] || "").trim();
      var sponsorIdKey = normalizeDownlineId(sponsorRaw);
      var sponsorNameKey = normalizeDownlineName(sponsorRaw);
      var sponsorPhoneKey = normalizeDownlinePhone(sponsorRaw);
      var matchedParent = null;
      for (var parentIndex = 0; parentIndex < parentKeys.length; parentIndex++) {
        var parent = parentKeys[parentIndex];
        if ((sponsorIdKey && sponsorIdKey === parent.id) ||
            (sponsorNameKey && parent.name && sponsorNameKey === parent.name) ||
            (sponsorPhoneKey && parent.phone && sponsorPhoneKey === parent.phone)) {
          matchedParent = parent;
          break;
        }
      }
      if (!downId || seenDownline[normalizedDownId] || !matchedParent) continue;
      seenDownline[normalizedDownId] = true;
      var downName = String(values[di][nameIdxForDownline] || "").trim();
      var downPhone = String(values[di][mobIdx] || "").trim();
      downlineMembers.push({
        memberId: downId,
        name: downName,
        // Return the canonical parent member ID, not a legacy sponsor name/phone.
        // The Android hierarchy can then reliably calculate L1/L2/L3.
        sponsorId: matchedParent.id,
        joiningDate: String(values[di][dateIdxForDownline] || "").trim(),
        status: String(values[di][statusIdx] || "Active").trim(),
        level: levelNo
      });
      nextParentKeys.push({
        id: normalizedDownId,
        name: normalizeDownlineName(downName),
        phone: normalizeDownlinePhone(downPhone)
      });
    }
    parentKeys = nextParentKeys;
  }

  var sharedData = getAllDataForAdmin(ss);
  var memberSipTransactions = (sharedData.sip_transactions || []).filter(function(item) {
    return String(item.memberId || "").trim().toLowerCase() === matched.memberId.toLowerCase();
  });
  var memberTradingTrades = (sharedData.tradingTrades || []).filter(function(item) {
    return String(item.memberId || "").trim().toLowerCase() === matched.memberId.toLowerCase()
      || String(item.clientId || "").trim().toLowerCase() === matched.memberId.toLowerCase();
  });
  var memberTradingCommissions = (sharedData.tradingCommissions || []).filter(function(item) {
    return normalizeDownlineId(item.referrerMemberId) === normalizeDownlineId(matched.memberId);
  });
  var memberSchemeCommissions = (sharedData.schemeCommissions || []).filter(function(item) {
    return normalizeDownlineId(item.memberId) === normalizeDownlineId(matched.memberId);
  });
  ensureHealthSheets_(ss);
  ss.getSheetByName("Health_Usage").appendRow(["USE_"+Utilities.getUuid(),matched.memberId,"APP_LOGIN",new Date()]);
  var memberSessionToken = Utilities.getUuid() + Utilities.getUuid();
  PropertiesService.getScriptProperties().setProperty("QI_MEMBER_SESSION_" + memberSessionToken, JSON.stringify({memberId:matched.memberId, expiresAt:Date.now()+30*24*60*60*1000}));
  return jsonResponse({
    status:"SUCCESS",
    authenticated:true,
    // Keep the canonical key and legacy aliases so older/newer Android clients
    // can consume the same server-issued session without weakening authentication.
    memberSessionToken:memberSessionToken,
    member_session_token:memberSessionToken,
    memberToken:memberSessionToken,
    members:[matched],
    plans:plans,
    payments:payments,
    installments:payments,
    downlineMembers:downlineMembers,
    winners:sharedData.winners || [],
    announcements:sharedData.announcements || [],
    assets:sharedData.assets || [],
    sip_transactions:memberSipTransactions,
    tradingTrades:memberTradingTrades,
    tradingCommissions:memberTradingCommissions,
    schemeCommissions:memberSchemeCommissions
  });
}

function getTradingTradeList(ss) {
  var sheet = ss.getSheetByName("Trading_Transactions");
  var values = sheet ? sheet.getDataRange().getValues() : [];
  var list = [];
  for (var i = 1; i < values.length; i++) {
    var r = values[i];
    if (r[0]) list.push({
      tradeId:String(r[0]), clientId:String(r[1] || ""), clientName:String(r[2] || ""),
      memberId:String(r[3] || ""), referralMemberId:String(r[4] || ""),
      grossProfit:Number(r[5] || 0), tradingCharges:Number(r[6] || 0), netProfit:Number(r[7] || 0),
      clientShare:Number(r[8] || 0), managementFee:Number(r[9] || 0), referralPool:Number(r[10] || 0),
      quantumRetainedFee:Number(r[11] || 0), tradeDate:String(r[12] || ""), remarks:String(r[13] || "")
    });
  }
  return list.reverse();
}

function getTradingCommissionList(ss) {
  var sheet = ss.getSheetByName("Trading_Commissions");
  var values = sheet ? sheet.getDataRange().getValues() : [];
  var list = [];
  for (var i = 1; i < values.length; i++) {
    var r = values[i];
    if (r[0]) list.push({
      commissionId:String(r[0]), tradeId:String(r[1] || ""), clientId:String(r[2] || ""),
      referrerMemberId:String(r[3] || ""), level:Number(r[4] || 0), poolSharePercent:Number(r[5] || 0),
      commissionAmount:Number(r[6] || 0), status:String(r[7] || "Pending"), date:String(r[8] || ""), paidDate:String(r[9] || ""), paymentMethod:String(r[10] || ""), transactionNumber:String(r[11] || ""), paidAmount:Number(r[12] || (String(r[7] || "").toLowerCase() === "paid" ? r[6] : 0)), balanceAmount:Number(r[13] !== undefined && r[13] !== "" ? r[13] : (String(r[7] || "").toLowerCase() === "paid" ? 0 : Math.max(0, Number(r[6] || 0) - Number(r[12] || 0))))
    });
  }
  return list.reverse();
}

function getSchemeCommissionList(ss) {
              var sheet = ss.getSheetByName("Scheme_Commissions");
              var values = sheet ? sheet.getDataRange().getValues() : [];
              var list = [];
              for (var i = 1; i < values.length; i++) {
                var r = values[i];
                if (r[0]) list.push({
                  entryId:String(r[0]), memberId:String(r[1] || ""), amount:Number(r[2] || 0),
                  entryType:String(r[3] || ""), date:String(r[4] || ""),
                  paymentMethod:String(r[5] || ""), transactionNumber:String(r[6] || ""), remarks:String(r[7] || "")
                });
              }
              return list.reverse();
            }

            function recordSchemeCommission(request) {
              var p = request.entry || {};
              var memberId = String(p.memberId || "").trim();
              var amount = Number(p.amount);
              if (!memberId || !isFinite(amount) || amount <= 0) return jsonResponse({status:"ERROR", message:"Member ID and a positive earned commission amount are required."});
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              var membersSheet = ss.getSheetByName("Members");
              var memberRows = membersSheet ? membersSheet.getDataRange().getValues() : [];
              var memberFound = false;
              for (var mi = 1; mi < memberRows.length; mi++) if (String(memberRows[mi][0] || "").trim().toLowerCase() === memberId.toLowerCase()) { memberFound = true; break; }
              if (!memberFound) return jsonResponse({status:"ERROR", message:"Member ID was not found in the Members sheet."});
              var sheet = ss.getSheetByName("Scheme_Commissions");
              var remarks = String(p.remarks || "");
              // Idempotency guard for automatic plan commissions: retries must not duplicate credits.
              if (remarks.indexOf("AUTO_PLAN:") === 0) {
                var existing = sheet.getDataRange().getValues();
                for (var ei = 1; ei < existing.length; ei++) {
                  if (String(existing[ei][1] || "").trim().toLowerCase() === memberId.toLowerCase() &&
                      String(existing[ei][3] || "").toUpperCase() === "EARNED" &&
                      String(existing[ei][7] || "") === remarks) {
                    return jsonResponse({status:"SUCCESS", message:"This plan commission was already credited.", entryId:String(existing[ei][0] || "")});
                  }
                }
              }
              var entryId = "SC_EARN_" + Utilities.getUuid();
              sheet.appendRow([entryId, memberId, amount, "EARNED", String(p.date || new Date().toLocaleDateString("en-GB")), "", "", remarks]);
              return jsonResponse({status:"SUCCESS", message:"Scheme commission earned entry saved.", entryId:entryId});
            }

            function paySchemeCommission(request) {
              var p = request.entry || {};
              var memberId = String(p.memberId || "").trim();
              var amount = Number(p.amount);
              if (!memberId || !isFinite(amount) || amount <= 0) return jsonResponse({status:"ERROR", message:"Member ID and a positive payout amount are required."});
              var ss = SpreadsheetApp.getActiveSpreadsheet();
              ensureAll7SheetsExist(ss);
              var sheet = ss.getSheetByName("Scheme_Commissions");
              var rows = sheet.getDataRange().getValues();
              var earned = 0, paid = 0;
              for (var i = 1; i < rows.length; i++) {
                if (String(rows[i][1] || "").trim() === memberId) {
                  if (String(rows[i][3] || "").toUpperCase() === "EARNED") earned += Number(rows[i][2] || 0);
                  if (String(rows[i][3] || "").toUpperCase() === "PAID") paid += Number(rows[i][2] || 0);
                }
              }
              var pending = earned - paid;
              if (amount > pending + 0.0001) return jsonResponse({status:"ERROR", message:"Payout exceeds the pending scheme commission balance of " + pending + "."});
              var entryId = "SC_PAY_" + Utilities.getUuid();
              sheet.appendRow([entryId, memberId, amount, "PAID", String(p.date || new Date().toLocaleDateString("en-GB")), String(p.paymentMethod || ""), String(p.transactionNumber || ""), String(p.remarks || "")]);
              return jsonResponse({status:"SUCCESS", message:"Scheme commission payout recorded in Google Sheets.", entryId:entryId});
            }

            function payTradingCommission(request) {
  var p = request.payment || {};
  var commissionId = String(p.commissionId || "").trim();
  var amount = Number(p.amount);
  var method = String(p.paymentMethod || "").trim();
  var txn = String(p.transactionNumber || "").trim();
  var date = String(p.paidDate || new Date().toLocaleDateString("en-GB"));
  if (!commissionId || !method || !isFinite(amount) || amount <= 0) return jsonResponse({status:"ERROR", message:"Commission ID, positive payout amount and payment method are required."});
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheet = ss.getSheetByName("Trading_Commissions");
  if (!sheet || sheet.getLastRow() < 2) return jsonResponse({status:"ERROR", message:"Trading commission record was not found."});
  var values = sheet.getDataRange().getValues();
  for (var i = 1; i < values.length; i++) {
    if (String(values[i][0] || "").trim() === commissionId) {
      var total = Number(values[i][6] || 0);
      if (String(values[i][7] || "").toLowerCase() === "paid" && !values[i][12]) return jsonResponse({status:"ERROR", message:"This commission was already paid before balance tracking was enabled."});
      var paid = Number(values[i][12] || 0);
      var balance = values[i][13] === "" || values[i][13] === undefined ? Math.max(0, total - paid) : Number(values[i][13]);
      if (amount > balance + 0.009) return jsonResponse({status:"ERROR", message:"Payout exceeds the remaining commission balance."});
      var newPaid = paid + amount;
      var newBalance = Math.max(0, total - newPaid);
      var status = newBalance <= 0.009 ? "Paid" : "Partially Paid";
      sheet.getRange(i + 1, 8).setValue(status);
      sheet.getRange(i + 1, 10, 1, 3).setValues([[date, method, txn]]);
      sheet.getRange(i + 1, 13, 1, 2).setValues([[newPaid, newBalance]]);
      var ledger = ss.getSheetByName("Trading_Commission_Payments");
      if (!ledger) {
        ledger = ss.insertSheet("Trading_Commission_Payments");
        ledger.appendRow(["Payment ID", "Commission ID", "Member ID", "Amount Paid", "Paid Date", "Payment Method", "Transaction Number"]);
      }
      ledger.appendRow(["TCP_" + Utilities.getUuid(), commissionId, String(values[i][3] || ""), amount, date, method, txn]);
      return jsonResponse({status:"SUCCESS", message:"Commission payment and remaining balance saved to Google Sheets.", paidAmount:newPaid, balanceAmount:newBalance, commissionStatus:status});
    }
  }
  return jsonResponse({status:"ERROR", message:"Trading commission record was not found."});
}

            function normalizeQuantumMemberId_(value) {
  return String(value || "").toLowerCase().replace(/[\s\u00a0-]+/g, "").replace(/^qi/i, "");
}

function saveTradingTrade(request) {
  var t = request.trade || {};
  var clientId = String(t.clientId || "").trim();
  var clientName = String(t.clientName || "").trim();
  var memberId = String(t.memberId || "").trim();
  var referralId = String(t.referralMemberId || "").trim();
  var gross = Number(t.grossProfit);
  var charges = Number(t.tradingCharges || 0);
  var date = String(t.tradeDate || new Date().toLocaleDateString("en-GB"));
  var remarks = String(t.remarks || "").trim();
  if (!clientId || !clientName || !memberId || !isFinite(gross) || gross < 0 || !isFinite(charges) || charges < 0 || charges > gross) {
    return jsonResponse({status:"ERROR", message:"Enter client ID, client name, a valid Sheet Member ID, and valid gross profit and charges. Charges cannot exceed gross profit."});
  }
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  ensureAll7SheetsExist(ss);
  var net = gross - charges;
  var clientShare = net * 0.80;
  var managementFee = net * 0.20;
  var referralPool = managementFee * 0.50;
  var tradeId = "TRD_" + Utilities.getUuid();

  // Monthly consolidated entry: allow only one saved profit record per member/month.
  var monthlyMatch = remarks.match(/^\[MONTHLY:(\d{4}-\d{2})\]/);
  if (monthlyMatch) {
    var existingTradeSheet = ss.getSheetByName("Trading_Transactions");
    var existingRows = existingTradeSheet.getDataRange().getValues();
    for (var existingIndex = 1; existingIndex < existingRows.length; existingIndex++) {
      var existingRemarks = String(existingRows[existingIndex][13] || "");
      if (normalizeQuantumMemberId_(existingRows[existingIndex][3]) === normalizeQuantumMemberId_(memberId) &&
          existingRemarks.indexOf("[MONTHLY:" + monthlyMatch[1] + "]") === 0) {
        return jsonResponse({status:"ERROR", message:"Monthly trading entry already exists for this member and month. Do not add it twice."});
      }
    }
  }

  var referralIds = [];
  var currentId = referralId;
  var memberSheet = ss.getSheetByName("Members");
  var memberRows = memberSheet.getDataRange().getValues();
  var headers = memberRows[0] || [];
  var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno"], 0);
  var sponsorIdx = findHeaderIndex(headers, ["sponsorid", "referralid", "sponsor", "referral"], 3);
  var clientMemberExists = false;
  for (var cm = 1; cm < memberRows.length; cm++) {
    if (normalizeQuantumMemberId_(memberRows[cm][idIdx]) === normalizeQuantumMemberId_(memberId)) { clientMemberExists = true; break; }
  }
  if (!clientMemberExists) return jsonResponse({status:"ERROR", message:"Client Member ID was not found in the Members sheet."});
  for (var level = 1; level <= 3 && currentId; level++) {
    var found = null;
    var currentKey = normalizeQuantumMemberId_(currentId);
    var currentNameKey = String(currentId || "").toLowerCase().replace(/\s+/g, " ").trim();
    var currentPhoneKey = String(currentId || "").replace(/\D/g, "").slice(-10);
    var nameIdxForReferral = findHeaderIndex(headers, ["name", "membername", "customername"], 1);
    var mobileIdxForReferral = findHeaderIndex(headers, ["mobile", "phone", "contact", "mobileno"], 2);
    for (var mi = 1; mi < memberRows.length; mi++) {
      var rowId = String(memberRows[mi][idIdx] || "").trim();
      var rowName = String(memberRows[mi][nameIdxForReferral] || "").toLowerCase().replace(/\s+/g, " ").trim();
      var rowPhone = String(memberRows[mi][mobileIdxForReferral] || "").replace(/\D/g, "").slice(-10);
      if (normalizeQuantumMemberId_(rowId) === currentKey ||
          (currentNameKey && rowName === currentNameKey) ||
          (currentPhoneKey.length === 10 && rowPhone === currentPhoneKey)) {
        found = memberRows[mi];
        break;
      }
    }
    if (!found) break;
    var canonicalReferrerId = String(found[idIdx] || "").trim();
    referralIds.push({memberId:canonicalReferrerId, level:level});
    currentId = String(found[sponsorIdx] || "").trim();
  }

  var rates = [50, 30, 20];
  var commissionTotal = 0;
  var commissionSheet = ss.getSheetByName("Trading_Commissions");
  for (var ri = 0; ri < referralIds.length; ri++) {
    var amount = referralPool * rates[ri] / 100;
    commissionTotal += amount;
    commissionSheet.appendRow(["COM_" + Utilities.getUuid(), tradeId, clientId, referralIds[ri].memberId, referralIds[ri].level, rates[ri], amount, "Pending", date, "", "", "", 0, amount]);
  }
  var retainedFee = managementFee - commissionTotal;
  var tradeSheet = ss.getSheetByName("Trading_Transactions");
  tradeSheet.appendRow([tradeId, clientId, clientName, memberId, referralId, gross, charges, net, clientShare, managementFee, referralPool, retainedFee, date, remarks]);

  return jsonResponse({
    status:"SUCCESS", message:"Trading profit split and referral commissions saved to Google Sheets.",
    trade:{tradeId:tradeId, grossProfit:gross, tradingCharges:charges, netProfit:net, clientShare:clientShare, managementFee:managementFee, referralPool:referralPool, quantumRetainedFee:retainedFee}
  });
}

function getSchemeList(ss) {
  var sheet = ss.getSheetByName("Schemes");
  var values = sheet ? sheet.getDataRange().getValues() : [];
  var list = [];
  for (var i = 1; i < values.length; i++) {
    var row = values[i];
    if (row[0] && row[1]) list.push({
      schemeId:String(row[0]), name:String(row[1]), monthlyAmount:Number(row[2] || 0),
      durationMonths:Number(row[3] || 0), expectedReturn:Number(row[4] || 0),
      description:String(row[5] || ""), status:String(row[6] || "Active")
    });
  }
  return list;
}

function processSyncData(ss, rawData) {
  var json = JSON.parse(rawData);

  // 1. Members Sheet
  var mSheet = ss.getSheetByName("Members");
  if (json.members && json.members.length > 0) {
    var mData = mSheet.getDataRange().getValues();
    var existingIds = {};
    for (var i = 1; i < mData.length; i++) {
      var idKey = String(mData[i][0] || "").trim().toLowerCase();
      if (idKey) existingIds[idKey] = i + 1;
    }

    json.members.forEach(function(m) {
      var mId = String(m.memberId || "").trim();
      var idKey = mId.toLowerCase();
      var targetRow = existingIds[idKey];
      var existingPin = targetRow ? String(mSheet.getRange(targetRow, 6).getValue() || "") : "";
      var rowValues = [
        mId,
        m.name || "",
        m.mobile || "",
        m.sponsorId || "",
        m.joiningDate || "",
        m.passwordPin || existingPin,
        m.status || "Active",
        m.photoUri || ""
      ];

      if (targetRow) {
        mSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
      } else {
        mSheet.appendRow(rowValues);
        existingIds[idKey] = mSheet.getLastRow();
      }
    });
  }

  // 2. Plans Sheet
  var planSheet = ss.getSheetByName("Plans");
  if (json.plans && json.plans.length > 0) {
    var pData = planSheet.getDataRange().getValues();
    var existingPlanRowsById = Object.create(null);
    var existingPlanRowsByComposite = Object.create(null);
    for (var j = 1; j < pData.length; j++) {
      if (pData[j][1] && pData[j][2]) {
        var key = String(pData[j][1]).trim() + "_" + String(pData[j][2]).trim();
        if (!existingPlanRowsByComposite[key]) existingPlanRowsByComposite[key] = [];
        existingPlanRowsByComposite[key].push(j + 1);
      }
      if (pData[j][0]) {
        existingPlanRowsById[String(pData[j][0]).trim()] = j + 1;
      }
    }

    json.plans.forEach(function(p) {
      var pId = String(p.planId || "").trim();
      var mId = String(p.memberId || "").trim();
      var pNum = String(p.planNumber || "").trim();
      var pKey = mId + "_" + pNum;
      var rowValues = [
        pId,
        p.memberId || "",
        p.planNumber || 1,
        p.monthlyAmount || 500,
        p.durationMonths || 24,
        p.startDate || "",
        p.expectedCompletionDate || "",
        p.status || "Active"
      ];

      var targetRow = pId ? existingPlanRowsById[pId] : null;
      if (!targetRow && !pId) {
        var matchingPlanRows = existingPlanRowsByComposite[pKey] || [];
        if (matchingPlanRows.length === 1) targetRow = matchingPlanRows[0];
      }
      if (targetRow) {
        planSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
      } else {
        planSheet.appendRow(rowValues);
        var newPlanRow = planSheet.getLastRow();
        if (pId) existingPlanRowsById[pId] = newPlanRow;
        if (!existingPlanRowsByComposite[pKey]) existingPlanRowsByComposite[pKey] = [];
        existingPlanRowsByComposite[pKey].push(newPlanRow);
        // Credit the fixed 3-level referral reward only once per new ₹500 / 24-month member plan.
        if (Number(p.monthlyAmount || 500) === 500 && Number(p.durationMonths || 24) === 24) {
          var memberRecord = findQuantumMemberRecord_(ss, mId);
          if (memberRecord) credit500PlanReferralCommissions_(ss, mId, memberRecord.sponsorId);
        }
      }
    });
  }

  // 3. Payments Sheet
  var paySheet = ss.getSheetByName("Payments");
  if (json.installments && json.installments.length > 0) {
    var payData = paySheet.getDataRange().getValues();
    var existingInstRowsById = Object.create(null);
    var existingInstRowsByComposite = Object.create(null);
    for (var k = 1; k < payData.length; k++) {
      if (payData[k][1] && payData[k][2] && payData[k][3]) {
        var instKey = String(payData[k][2]).trim() + "_" + String(payData[k][1]).trim() + "_" + String(payData[k][3]).trim();
        if (!existingInstRowsByComposite[instKey]) existingInstRowsByComposite[instKey] = [];
        existingInstRowsByComposite[instKey].push(k + 1);
      }
      if (payData[k][0]) {
        existingInstRowsById[String(payData[k][0]).trim()] = k + 1;
      }
    }

    json.installments.forEach(function(inst) {
      var instId = String(inst.installmentId || "").trim();
      var mId = String(inst.memberId || "").trim();
      var pId = String(inst.planId || "").trim();
      var mNum = String(inst.monthNumber || "").trim();
      var instKey = mId + "_" + pId + "_" + mNum;
      var rowValues = [
        instId,
        inst.planId || "",
        inst.memberId || "",
        inst.monthNumber || 1,
        inst.dueDate || "",
        inst.amount || 500,
        inst.status || "Pending",
        inst.paymentDate || "",
        inst.transactionNumber || "",
        inst.remarks || ""
      ];

      var targetRow = instId ? existingInstRowsById[instId] : null;
      if (!targetRow && !instId) {
        var matchingInstRows = existingInstRowsByComposite[instKey] || [];
        if (matchingInstRows.length === 1) targetRow = matchingInstRows[0];
      }
      if (targetRow) {
        paySheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
      } else {
        paySheet.appendRow(rowValues);
        var newInstRow = paySheet.getLastRow();
        if (instId) existingInstRowsById[instId] = newInstRow;
        if (!existingInstRowsByComposite[instKey]) existingInstRowsByComposite[instKey] = [];
        existingInstRowsByComposite[instKey].push(newInstRow);
      }
    });
  }

  // 4. Winners Sheet
  var winnerSheet = ss.getSheetByName("Winners");
  if (json.winners && json.winners.length > 0) {
    var wData = winnerSheet.getDataRange().getValues();
    var existingWIdxs = {};
    for (var wi = 1; wi < wData.length; wi++) {
      var monthKey = String(wData[wi][2] || "").trim().toLowerCase();
      if (monthKey) existingWIdxs[monthKey] = wi + 1;
    }

    json.winners.forEach(function(w, idx) {
      var mKey = String(w.monthName || "").trim().toLowerCase();
      var targetRow = existingWIdxs[mKey];
      var rowValues = [
        w.memberId || "",
        w.name || "",
        w.monthName || "",
        w.prizeAmount || "₹12,000",
        w.dateAnnounced || "",
        w.remarks || "Committee Lucky Draw Winner",
        idx === 0 ? "TRUE" : "FALSE"
      ];

      if (targetRow) {
        winnerSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
      } else {
        winnerSheet.appendRow(rowValues);
        existingWIdxs[mKey] = winnerSheet.getLastRow();
      }
    });
  }

  // 5. Announcements Sheet
  var annSheet = ss.getSheetByName("Announcements");
  if (json.announcements && json.announcements.length > 0) {
    var aData = annSheet.getDataRange().getValues();
    var existingAIdxs = {};
    for (var ai = 1; ai < aData.length; ai++) {
      var aIdKey = String(aData[ai][0] || "").trim().toLowerCase();
      var aTitleKey = String(aData[ai][1] || "").trim().toLowerCase();
      if (aIdKey) existingAIdxs[aIdKey] = ai + 1;
      if (aTitleKey) existingAIdxs[aTitleKey] = ai + 1;
    }

    json.announcements.forEach(function(ann) {
      var idKey = String(ann.id || "").trim().toLowerCase();
      var titleKey = String(ann.title || "").trim().toLowerCase();
      var targetRow = existingAIdxs[idKey] || (titleKey ? existingAIdxs[titleKey] : null);
      var rowValues = [
        ann.id || "ANN_" + Date.now(),
        ann.title || "",
        ann.message || "",
        ann.datePosted || "",
        ann.category || "Notice",
        ann.isActive === false ? "FALSE" : "TRUE",
        ann.mustAcknowledgeOnLogin === false ? "FALSE" : "TRUE",
        ann.author || "Qurratulain Committee"
      ];

      if (targetRow) {
        annSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
      } else {
        annSheet.appendRow(rowValues);
        var newLast = annSheet.getLastRow();
        if (idKey) existingAIdxs[idKey] = newLast;
        if (titleKey) existingAIdxs[titleKey] = newLast;
      }
    });
  }

  // 6. Assets Sheet (Supports GOOGLEFINANCE formulas)
  var assetSheet = ss.getSheetByName("Assets");
  if (json.assets && json.assets.length > 0) {
    var astData = assetSheet.getDataRange().getValues();
    var existingAstIds = {};
    for (var ai = 1; ai < astData.length; ai++) {
      var aIdKey = String(astData[ai][0] || "").trim().toLowerCase();
      var aNameKey = String(astData[ai][1] || "").trim().toLowerCase();
      if (aIdKey) existingAstIds[aIdKey] = ai + 1;
      if (aNameKey) existingAstIds[aNameKey] = ai + 1;
    }

    json.assets.forEach(function(a) {
      var aIdKey = String(a.assetId || "").trim().toLowerCase();
      var aNameKey = String(a.assetName || "").trim().toLowerCase();
      var targetRow = existingAstIds[aIdKey] || existingAstIds[aNameKey];
      var formula = String(a.googleFinanceFormula || "").trim();
      var rowValues = [
        a.assetId || ("AST_" + Date.now()),
        a.assetName || "",
        a.category || "General",
        a.livePrice || 0.0,
        formula,
        a.tickerSymbol || "",
        a.lastUpdated || ""
      ];

      if (targetRow) {
        assetSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
        if (formula.indexOf("=") === 0) {
          assetSheet.getRange(targetRow, 5).setFormula(formula);
        }
      } else {
        assetSheet.appendRow(rowValues);
        var newLastRow = assetSheet.getLastRow();
        if (formula.indexOf("=") === 0) {
          assetSheet.getRange(newLastRow, 5).setFormula(formula);
        }
        if (aIdKey) existingAstIds[aIdKey] = newLastRow;
        if (aNameKey) existingAstIds[aNameKey] = newLastRow;
      }
    });
  }

  // 7. SIP Transactions Sheet
  var sipSheet = ss.getSheetByName("SIP_Transactions");
  if (json.sip_transactions && json.sip_transactions.length > 0) {
    var sData = sipSheet.getDataRange().getValues();
    var existingTxnIds = {};
    for (var si = 1; si < sData.length; si++) {
      var tIdKey = String(sData[si][0] || "").trim().toLowerCase();
      if (tIdKey) existingTxnIds[tIdKey] = si + 1;
    }

    json.sip_transactions.forEach(function(st) {
      var tIdKey = String(st.transactionId || "").trim().toLowerCase();
      var targetRow = existingTxnIds[tIdKey];
      var rowValues = [
        st.transactionId || ("SIP_" + Date.now()),
        st.memberId || "",
        st.assetId || "",
        st.type || "BUY",
        st.amount || 0.0,
        st.units || 0.0,
        st.date || "",
        st.remarks || ""
      ];

      if (targetRow) {
        sipSheet.getRange(targetRow, 1, 1, rowValues.length).setValues([rowValues]);
      } else {
        sipSheet.appendRow(rowValues);
        var newLastRow = sipSheet.getLastRow();
        if (tIdKey) existingTxnIds[tIdKey] = newLastRow;
      }
    });
  }

  return ContentService.createTextOutput(JSON.stringify({
    status: "SUCCESS",
    message: "All 7 Sheets updated successfully in Google Spreadsheet!"
  })).setMimeType(ContentService.MimeType.JSON);
}


// ================= ₹500 PLAN REFERRAL COMMISSION =================
// Fixed one-time referral credit per enrolled member:
// Level 1 = ₹50, Level 2 = ₹30, Level 3 = ₹20.
// Credits are written to Scheme_Commissions and are idempotent.
function findQuantumMemberRecord_(ss, memberId) {
  var sh = ss.getSheetByName("Members");
  if (!sh || sh.getLastRow() < 2) return null;
  var rows = sh.getDataRange().getDisplayValues();
  var headers = rows[0] || [];
  var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno", "sno", "serial"], 0);
  var nameIdx = findHeaderIndex(headers, ["name", "membername", "customername"], 1);
  var mobileIdx = findHeaderIndex(headers, ["mobile", "phone", "contact", "mobileno"], 2);
  var sponsorIdx = findHeaderIndex(headers, ["sponsorid", "referralid", "sponsor", "referral"], 3);
  var target = normalizeQuantumMemberId_(memberId);
  for (var i = 1; i < rows.length; i++) {
    if (normalizeQuantumMemberId_(rows[i][idIdx]) === target) {
      return {
        memberId: String(rows[i][idIdx] || "").trim(),
        name: String(rows[i][nameIdx] || "").trim(),
        mobile: String(rows[i][mobileIdx] || "").trim(),
        sponsorId: String(rows[i][sponsorIdx] || "").trim()
      };
    }
  }
  return null;
}

function credit500PlanReferralCommissions_(ss, downlineMemberId, firstSponsorId) {
  var commissionSheet = ss.getSheetByName("Scheme_Commissions");
  if (!commissionSheet) throw new Error("Scheme_Commissions sheet is missing.");
  var memberSheet = ss.getSheetByName("Members");
  if (!memberSheet || memberSheet.getLastRow() < 2) return;
  var members = memberSheet.getDataRange().getDisplayValues();
  var headers = members[0] || [];
  var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno", "sno", "serial"], 0);
  var nameIdx = findHeaderIndex(headers, ["name", "membername", "customername"], 1);
  var mobileIdx = findHeaderIndex(headers, ["mobile", "phone", "contact", "mobileno"], 2);
  var sponsorIdx = findHeaderIndex(headers, ["sponsorid", "referralid", "sponsor", "referral"], 3);
  var rates = [50, 30, 20];
  var existing = commissionSheet.getDataRange().getValues();
  var currentSponsor = String(firstSponsorId || "").trim();
  var downlineKey = normalizeQuantumMemberId_(downlineMemberId);
  var visited = {};
  for (var level = 1; level <= 3 && currentSponsor; level++) {
    var idKey = normalizeQuantumMemberId_(currentSponsor);
    var nameKey = String(currentSponsor).toLowerCase().replace(/\s+/g, " ").trim();
    var phoneKey = String(currentSponsor).replace(/\D/g, "").slice(-10);
    if (visited[idKey] || (phoneKey.length === 10 && visited["PHONE:" + phoneKey])) break;
    visited[idKey] = true;
    if (phoneKey.length === 10) visited["PHONE:" + phoneKey] = true;
    var found = null;
    for (var i = 1; i < members.length; i++) {
      var rowId = String(members[i][idIdx] || "").trim();
      var rowName = String(members[i][nameIdx] || "").toLowerCase().replace(/\s+/g, " ").trim();
      var rowPhone = String(members[i][mobileIdx] || "").replace(/\D/g, "").slice(-10);
      if (normalizeQuantumMemberId_(rowId) === idKey ||
          (nameKey && rowName === nameKey) ||
          (phoneKey.length === 10 && rowPhone === phoneKey)) {
        found = members[i];
        break;
      }
    }
    if (!found) break;
    var referrerId = String(found[idIdx] || "").trim();
    if (!referrerId || normalizeQuantumMemberId_(referrerId) === downlineKey) break;
    var remarkKey = "AUTO_PLAN:" + downlineKey + ":L" + level;
    var alreadyCredited = false;
    for (var e = 1; e < existing.length; e++) {
      if (normalizeQuantumMemberId_(existing[e][1]) === normalizeQuantumMemberId_(referrerId) &&
          String(existing[e][3] || "").toUpperCase() === "EARNED" &&
          String(existing[e][7] || "") === remarkKey) {
        alreadyCredited = true;
        break;
      }
    }
    if (!alreadyCredited) {
      commissionSheet.appendRow([
        "SC_AUTO_" + Utilities.getUuid(),
        referrerId,
        rates[level - 1],
        "EARNED",
        new Date().toLocaleDateString("en-GB"),
        "",
        "",
        remarkKey
      ]);
      existing.push(["", referrerId, rates[level - 1], "EARNED", "", "", "", remarkKey]);
    }
    currentSponsor = String(found[sponsorIdx] || "").trim();
  }
}

// Run this once after replacing the Apps Script to credit existing eligible ₹500 / 24-month plans.
// Safe to run again: existing AUTO_PLAN entries are detected and not duplicated.
function backfill500PlanReferralCommissions() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  ensureAll7SheetsExist(ss);
  var plans = ss.getSheetByName("Plans").getDataRange().getValues();
  var processed = 0;
  for (var i = 1; i < plans.length; i++) {
    var memberId = String(plans[i][1] || "").trim();
    var monthlyAmount = Number(plans[i][3] || 0);
    var durationMonths = Number(plans[i][4] || 0);
    if (!memberId || monthlyAmount !== 500 || durationMonths !== 24) continue;
    var member = findQuantumMemberRecord_(ss, memberId);
    if (!member) continue;
    credit500PlanReferralCommissions_(ss, memberId, member.sponsorId);
    processed++;
  }
  ss.toast("Checked " + processed + " eligible ₹500 plans. Existing credits were not duplicated.", "Quantum Investment", 8);
  return processed;
}

function ensureAll7SheetsExist(ss) {
  getOrCreateSheet(ss, "Members", ["Member ID", "Name", "Mobile", "Sponsor ID", "Joining Date", "Password / PIN", "Status", "Photo URI"], "#D9EAD3");
  getOrCreateSheet(ss, "Plans", ["Plan ID", "Member ID", "Plan #", "Monthly Amount", "Duration (Months)", "Start Date", "Expected Completion", "Status"], "#CFE2F3");
  getOrCreateSheet(ss, "Payments", ["Installment ID", "Plan ID", "Member ID", "Month #", "Due Date", "Amount Paid", "Status", "Payment Date", "Txn Number", "Remarks"], "#FFF2CC");
  getOrCreateSheet(ss, "Winners", ["Member ID", "Name", "Month", "Prize Amount", "Announced Date", "Remarks", "Is Active Winner"], "#FCE5CD");
  getOrCreateSheet(ss, "Announcements", ["Announcement ID", "Title", "Message", "Date Posted", "Category", "Is Active", "Must Acknowledge", "Author"], "#EAD1DC");
  getOrCreateSheet(ss, "Assets", ["Asset ID", "Asset Name", "Category", "Live Price (₹)", "GOOGLEFINANCE Formula", "Ticker Symbol", "Last Updated"], "#D0E0E3");
  getOrCreateSheet(ss, "SIP_Transactions", ["Transaction ID", "Member ID", "Asset ID", "Type", "Amount (₹)", "Units", "Date", "Remarks"], "#E6B8AF");
  getOrCreateSheet(ss, "Schemes", ["Scheme ID", "Scheme Name", "Monthly Amount", "Duration (Months)", "Expected Return (%)", "Description", "Status", "Created Date"], "#D9D2E9");
  getOrCreateSheet(ss, "Trading_Transactions", ["Trade ID", "Client ID", "Client Name", "Member ID", "Referral Member ID", "Gross Profit", "Trading Charges", "Net Profit", "Client Share 80%", "Management Fee 20%", "Referral Pool", "Quantum Retained Fee", "Trade Date", "Remarks"], "#C9DAF8");
  getOrCreateSheet(ss, "Trading_Commissions", ["Commission ID", "Trade ID", "Client ID", "Referrer Member ID", "Level", "Pool Share (%)", "Commission Amount", "Status", "Date"], "#D9EAD3");
              var tradingCommissionSheet = ss.getSheetByName("Trading_Commissions");
              if (tradingCommissionSheet.getLastColumn() < 14) tradingCommissionSheet.getRange(1, 1, 1, 14).setValues([["Commission ID", "Trade ID", "Client ID", "Referrer Member ID", "Level", "Pool Share (%)", "Commission Amount", "Status", "Date", "Paid Date", "Payment Method", "Transaction Number", "Paid Amount", "Balance Amount"]]);
              getOrCreateSheet(ss, "Trading_Commission_Payments", ["Payment ID", "Commission ID", "Member ID", "Amount Paid", "Paid Date", "Payment Method", "Transaction Number"], "#D9EAD3");
              getOrCreateSheet(ss, "Scheme_Commissions", ["Entry ID", "Member ID", "Amount", "Entry Type", "Date", "Payment Method", "Transaction Number", "Remarks"], "#FCE5CD");
  ensureHealthSheets_(ss);
}

function getOrCreateSheet(ss, name, headers, tabColor) {
  var sheet = ss.getSheetByName(name);
  if (!sheet) {
    sheet = ss.insertSheet(name);
  }
  if (tabColor) {
    try { sheet.setTabColor(tabColor); } catch(e) {}
  }
  if (sheet.getLastRow() === 0) {
    sheet.appendRow(headers);
    var headerRange = sheet.getRange(1, 1, 1, headers.length);
    headerRange.setFontWeight("bold");
    headerRange.setBackground(tabColor || "#D9EAD3");
    headerRange.setHorizontalAlignment("center");
    sheet.setFrozenRows(1);
  }
  return sheet;
}

function findHeaderIndex(headers, aliases, defaultIdx) {
  if (!headers || !headers.length) return defaultIdx;
  for (var i = 0; i < headers.length; i++) {
    var h = String(headers[i] || "").toLowerCase().replace(/[^a-z0-9]/g, "");
    for (var a = 0; a < aliases.length; a++) {
      var alias = String(aliases[a] || "").toLowerCase().replace(/[^a-z0-9]/g, "");
      // Ignore non-Latin aliases after normalization; an empty alias matches every header.
      if (alias && h.indexOf(alias) !== -1) {
        return i;
      }
    }
  }
  return defaultIdx;
}


// ================= QUANTUM HEALTH & LIFESTYLE MODULE =================
function ensureHealthSheets_(ss) {
  getOrCreateSheet(ss, "Health_Profile", ["Member ID","Age","Height CM","Weight KG","Target Weight KG","Fitness Goal","Activity Level","Updated At"], "#D9EAD3");
  getOrCreateSheet(ss, "Health_Entries", ["Record ID","Member ID","Entry Date","Category","Activity","Value","Unit","Duration Minutes","Details","Created At","Updated At"], "#CFE2F3");
  getOrCreateSheet(ss, "Health_Goals", ["Goal ID","Member ID","Goal Date","Goal Type","Target Value","Unit","Created At"], "#FFF2CC");
  getOrCreateSheet(ss, "Health_Usage", ["Usage ID","Member ID","Activity","Used At"], "#EAD1DC");
  getOrCreateSheet(ss, "Health_AI_Reports", ["Report ID","Member ID","Period Type","Period Start","Period End","Summary","Advice","Created At"], "#D0E0E3");
}
function healthMemberFromToken_(token) {
  if (!token || String(token).length < 32) return null;
  var key = "QI_MEMBER_SESSION_" + String(token);
  var raw = PropertiesService.getScriptProperties().getProperty(key);
  if (!raw) return null;
  try {
    var session = JSON.parse(raw);
    if (Number(session.expiresAt || 0) < Date.now()) {
      PropertiesService.getScriptProperties().deleteProperty(key);
      return null;
    }
    return String(session.memberId || "");
  } catch (e) { return null; }
}
function healthMemberExists_(ss, memberId) {
  var sh = ss.getSheetByName("Members");
  if (!sh || sh.getLastRow() < 2) return false;
  var rows = sh.getRange(2,1,sh.getLastRow()-1,1).getDisplayValues();
  var target = normalizeQuantumMemberId_(memberId);
  return rows.some(function(r){ return normalizeQuantumMemberId_(r[0]) === target; });
}
function healthUpsertById_(sheet, id, row) {
  var values = sheet.getDataRange().getValues();
  for (var i=1;i<values.length;i++) {
    if (String(values[i][0] || "") === id) {
      sheet.getRange(i+1,1,1,row.length).setValues([row]);
      return;
    }
  }
  sheet.appendRow(row);
}
function ensureLifePlannerSheet_(ss) {
  var sheet = ss.getSheetByName("Life_Planner");
  if (!sheet) sheet = ss.insertSheet("Life_Planner");
  if (sheet.getLastRow() === 0) sheet.appendRow(["MemberID", "PlannerJSON", "UpdatedAt"]);
  return sheet;
}

function handleMemberPlannerRequest(request) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var memberId = healthMemberFromToken_(request.memberSessionToken);
  if (!memberId || !healthMemberExists_(ss, memberId)) {
    return jsonResponse({status:"ERROR",code:"MEMBER_AUTH_REQUIRED",message:"Please sign in again to access your Life Planner."});
  }
  var sheet = ensureLifePlannerSheet_(ss);
  var rows = sheet.getDataRange().getValues();
  var targetRow = -1;
  for (var i = 1; i < rows.length; i++) {
    if (normalizeQuantumMemberId_(rows[i][0]) === normalizeQuantumMemberId_(memberId)) {
      targetRow = i + 1;
      break;
    }
  }
  if (request.action === "PLANNER_GET_DATA") {
    return jsonResponse({status:"SUCCESS",data:targetRow > 0 ? String(rows[targetRow - 1][1] || "") : ""});
  }
  var data = String(request.data || "");
  if (!data || data.length > 45000) {
    return jsonResponse({status:"ERROR",message:"Planner data is empty or exceeds the safe storage limit."});
  }
  try {
    var parsed = JSON.parse(data);
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) throw new Error("Invalid planner object");
  } catch (e) {
    return jsonResponse({status:"ERROR",message:"Planner data format is invalid."});
  }
  var record = [memberId, data, new Date()];
  if (targetRow > 0) sheet.getRange(targetRow, 1, 1, record.length).setValues([record]);
  else sheet.appendRow(record);
  return jsonResponse({status:"SUCCESS",message:"Life Planner saved to Google Sheet."});
}

function handleMemberHealthRequest(request) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  ensureHealthSheets_(ss);
  var memberId = healthMemberFromToken_(request.memberSessionToken);
  if (!memberId || !healthMemberExists_(ss, memberId)) return jsonResponse({status:"ERROR",code:"MEMBER_AUTH_REQUIRED",message:"Please sign in again to access Health & Lifestyle."});
  var action = String(request.action || "");
  if (action === "UPDATE_MEMBER_PHOTO") {
    var photo = String(request.photoUri || "");
    if (photo.length > 45000) return jsonResponse({status:"ERROR",message:"Profile photo is too large for a Google Sheet cell."});
    var memberSheet = ss.getSheetByName("Members");
    var memberRows = memberSheet.getDataRange().getDisplayValues();
    var headers = memberRows[0] || [];
    var idIdx = findHeaderIndex(headers, ["memberid", "id", "memberno"], 0);
    var photoIdx = findHeaderIndex(headers, ["photo", "photouri", "profilepic", "image", "avatar"], 7);
    for (var pi = 1; pi < memberRows.length; pi++) {
      if (normalizeQuantumMemberId_(memberRows[pi][idIdx]) === normalizeQuantumMemberId_(memberId)) {
        memberSheet.getRange(pi + 1, photoIdx + 1).setValue(photo);
        return jsonResponse({status:"SUCCESS",message:"Profile photo saved to Google Sheet for cross-device access."});
      }
    }
    return jsonResponse({status:"ERROR",message:"Member account not found."});
  }
  if (action === "HEALTH_TRACK_USAGE") {
    ss.getSheetByName("Health_Usage").appendRow(["USE_"+Utilities.getUuid(),memberId,String(request.activity || "HEALTH_OPEN"),new Date()]);
    return jsonResponse({status:"SUCCESS",message:"Usage recorded."});
  }
  if (action === "HEALTH_SAVE_PROFILE") {
    var p = request.profile || {};
    var age = Number(p.age), height = Number(p.heightCm), weight = Number(p.weightKg), target = Number(p.targetWeightKg);
    if (!isFinite(age) || age < 13 || age > 110 || !isFinite(height) || height < 80 || height > 250 || !isFinite(weight) || weight < 20 || weight > 350 || !isFinite(target) || target < 20 || target > 350) return jsonResponse({status:"ERROR",message:"Enter valid age, height and weight details."});
    var row = [memberId,age,height,weight,target,String(p.fitnessGoal || "General Fitness"),String(p.activityLevel || "Moderate"),new Date()];
    var sh = ss.getSheetByName("Health_Profile"), rows = sh.getDataRange().getValues(), found = false;
    for (var i=1;i<rows.length;i++) if (normalizeQuantumMemberId_(rows[i][0]) === normalizeQuantumMemberId_(memberId)) { sh.getRange(i+1,1,1,row.length).setValues([row]); found=true; break; }
    if (!found) sh.appendRow(row);
    return jsonResponse({status:"SUCCESS",message:"Health profile saved.",profile:p});
  }
  if (action === "HEALTH_SAVE_ENTRY") {
    var e = request.entry || {};
    var category = String(e.category || "").toUpperCase();
    var allowed = ["EXERCISE","YOGA","WATER","READING","SLEEP","FOOD","NOTE"];
    var date = String(e.entryDate || "").trim();
    var activity = String(e.activity || "").trim();
    var value = Number(e.value || 0), duration = Number(e.durationMinutes || 0);
    if (allowed.indexOf(category) < 0 || !date || !activity || !isFinite(value) || value < 0 || !isFinite(duration) || duration < 0) return jsonResponse({status:"ERROR",message:"Entry category, date, activity and valid values are required."});
    var id = String(e.recordId || "") || "HLT_"+Utilities.getUuid();
    var now = new Date();
    var record = [id,memberId,date,category,activity,value,String(e.unit || ""),duration,String(e.details || "").slice(0,1000),now,now];
    healthUpsertById_(ss.getSheetByName("Health_Entries"),id,record);
    return jsonResponse({status:"SUCCESS",message:"Health entry saved to Google Sheet.",recordId:id});
  }
  if (action === "HEALTH_SAVE_AI_REPORT") {
    var report = request.report || {};
    var period = String(report.periodType || "Daily");
    var summary = String(report.summary || "").slice(0,4000);
    var advice = String(report.advice || "").slice(0,6000);
    if (!summary && !advice) return jsonResponse({status:"ERROR",message:"AI report content is empty."});
    var reportId = "HLR_" + Utilities.getUuid();
    ss.getSheetByName("Health_AI_Reports").appendRow([reportId,memberId,period,String(report.periodStart || ""),String(report.periodEnd || ""),summary,advice,new Date()]);
    return jsonResponse({status:"SUCCESS",message:"AI Trainer report saved.",reportId:reportId});
  }
  if (action === "HEALTH_DELETE_ENTRY") {
    var recordId = String(request.recordId || "");
    var sh = ss.getSheetByName("Health_Entries"), rows = sh.getDataRange().getValues();
    for (var i=rows.length-1;i>=1;i--) {
      if (String(rows[i][0]) === recordId && normalizeQuantumMemberId_(rows[i][1]) === normalizeQuantumMemberId_(memberId)) {
        sh.deleteRow(i+1); return jsonResponse({status:"SUCCESS",message:"Health entry deleted."});
      }
    }
    return jsonResponse({status:"ERROR",message:"Health entry not found."});
  }
  if (action === "HEALTH_GET_DATA") return jsonResponse({status:"SUCCESS",profile:healthProfileFor_(ss,memberId),entries:healthEntriesFor_(ss,memberId),goals:healthRowsForMember_(ss,"Health_Goals",memberId),aiReports:healthReportsFor_(ss,memberId),usageCount:healthUsageCount_(ss,memberId)});
  return jsonResponse({status:"ERROR",message:"Unsupported Health action."});
}
function healthProfileFor_(ss, memberId) {
  var rows=ss.getSheetByName("Health_Profile").getDataRange().getValues();
  for(var i=1;i<rows.length;i++) if(normalizeQuantumMemberId_(rows[i][0])===normalizeQuantumMemberId_(memberId)) return {memberId:String(rows[i][0]),age:Number(rows[i][1]||0),heightCm:Number(rows[i][2]||0),weightKg:Number(rows[i][3]||0),targetWeightKg:Number(rows[i][4]||0),fitnessGoal:String(rows[i][5]||""),activityLevel:String(rows[i][6]||"")};
  return null;
}
function healthDateKey_(value) {
  if (value instanceof Date && !isNaN(value.getTime())) {
    return Utilities.formatDate(value, Session.getScriptTimeZone(), "yyyy-MM-dd");
  }
  var raw = String(value || "").trim();
  if (!raw) return "";
  var parsed = new Date(raw);
  if (!isNaN(parsed.getTime())) {
    return Utilities.formatDate(parsed, Session.getScriptTimeZone(), "yyyy-MM-dd");
  }
  return raw;
}
function healthEntriesFor_(ss,memberId) {
  var rows=ss.getSheetByName("Health_Entries").getDataRange().getValues(), out=[];
  for(var i=1;i<rows.length;i++) if(normalizeQuantumMemberId_(rows[i][1])===normalizeQuantumMemberId_(memberId)) out.push({recordId:String(rows[i][0]),memberId:String(rows[i][1]),entryDate:healthDateKey_(rows[i][2]),category:String(rows[i][3]),activity:String(rows[i][4]),value:Number(rows[i][5]||0),unit:String(rows[i][6]||""),durationMinutes:Number(rows[i][7]||0),details:String(rows[i][8]||"")});
  return out.reverse();
}
function healthRowsForMember_(ss,sheetName,memberId) {
  var rows=ss.getSheetByName(sheetName).getDataRange().getValues(), out=[];
  for(var i=1;i<rows.length;i++) if(normalizeQuantumMemberId_(rows[i][1])===normalizeQuantumMemberId_(memberId)) out.push(rows[i]);
  return out;
}
function healthReportsFor_(ss,memberId) {
  var rows=ss.getSheetByName("Health_AI_Reports").getDataRange().getValues(), out=[];
  for(var i=1;i<rows.length;i++) if(normalizeQuantumMemberId_(rows[i][1])===normalizeQuantumMemberId_(memberId)) out.push({reportId:String(rows[i][0]),periodType:String(rows[i][2]),periodStart:String(rows[i][3]),periodEnd:String(rows[i][4]),summary:String(rows[i][5]),advice:String(rows[i][6]),createdAt:String(rows[i][7])});
  return out.reverse();
}
function healthUsageCount_(ss,memberId) {
  var rows=ss.getSheetByName("Health_Usage").getDataRange().getValues(), count=0, cutoff=Date.now()-30*24*60*60*1000;
  for(var i=1;i<rows.length;i++) if(normalizeQuantumMemberId_(rows[i][1])===normalizeQuantumMemberId_(memberId) && new Date(rows[i][3]).getTime()>=cutoff) count++;
  return count;
}
function handleAdminHealthRequest(request) {
  var ss=SpreadsheetApp.getActiveSpreadsheet(); ensureHealthSheets_(ss);
  var action=String(request.action||"");
  if(action==="HEALTH_ADMIN_MEMBER_REPORT") {
    var memberId=String(request.memberId||"").trim();
    if(!memberId || !healthMemberExists_(ss,memberId)) return jsonResponse({status:"ERROR",message:"Member not found."});
    return jsonResponse({status:"SUCCESS",memberId:memberId,profile:healthProfileFor_(ss,memberId),entries:healthEntriesFor_(ss,memberId),aiReports:healthReportsFor_(ss,memberId),usageCount:healthUsageCount_(ss,memberId)});
  }
  var rows=ss.getSheetByName("Health_Usage").getDataRange().getValues(), today=new Date(), todayKey=Utilities.formatDate(today,Session.getScriptTimeZone(),"yyyy-MM-dd"), weekCut=Date.now()-7*86400000, monthCut=Date.now()-30*86400000;
  var activeToday={}, activeWeek={}, activeMonth={}, entryRows=ss.getSheetByName("Health_Entries").getDataRange().getValues();
  for(var i=1;i<rows.length;i++) {
    var id=String(rows[i][1]||""), time=new Date(rows[i][3]).getTime();
    if(Utilities.formatDate(new Date(rows[i][3]),Session.getScriptTimeZone(),"yyyy-MM-dd")===todayKey) activeToday[id]=true;
    if(time>=weekCut) activeWeek[id]=true;
    if(time>=monthCut) activeMonth[id]=true;
  }
  var registered=ss.getSheetByName("Members").getLastRow()-1;
  return jsonResponse({status:"SUCCESS",registeredMembers:Math.max(0,registered),activeToday:Object.keys(activeToday).length,active7Days:Object.keys(activeWeek).length,active30Days:Object.keys(activeMonth).length,entriesToday:entryRows.slice(1).filter(function(r){return Utilities.formatDate(new Date(r[2]),Session.getScriptTimeZone(),"yyyy-MM-dd")===todayKey;}).length});
}


/* Invitation-only registration: no OTP or SMS verification is used. */
function ensureRegistrationSheets_(ss) {
  var invites = ss.getSheetByName("Registration_Invites");
  if (!invites) {
    invites = ss.insertSheet("Registration_Invites");
    invites.appendRow(["Token Hash","Created At","Expires At","Max Uses","Used Count","Active"]);
  }
  var requests = ss.getSheetByName("Registration_Requests");
  if (!requests) {
    requests = ss.insertSheet("Registration_Requests");
    requests.appendRow(["Request ID","Name","Mobile","Invitation Hash","Submitted At","Status","Reviewed At","Reviewed By","Rejection Reason","Member ID"]);
  }
  return {invites:invites, requests:requests};
}

function registrationHash_(value) {
  return Utilities.base64EncodeWebSafe(
    Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, String(value || ""), Utilities.Charset.UTF_8)
  ).replace(/=+$/g, "");
}

function createRegistrationInvite_(request) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheets = ensureRegistrationSheets_(ss);
  var token = Utilities.getUuid().replace(/-/g, "") + Utilities.getUuid().replace(/-/g, "").substring(0, 8);
  var days = Math.max(1, Math.min(90, Number(request.validDays || 14)));
  var maxUses = Math.max(1, Math.min(100, Number(request.maxUses || 1)));
  var expires = new Date(Date.now() + days * 24 * 60 * 60 * 1000);
  sheets.invites.appendRow([registrationHash_(token), new Date(), expires, maxUses, 0, true]);
  return jsonResponse({status:"SUCCESS", invitationToken:token, invitationLink:"quantuminvestment://register?invite=" + token, expiresAt:expires.toISOString(), maxUses:maxUses});
}

function submitRegistration_(request) {
  var name = String(request.name || "").trim().replace(/\s+/g, " ");
  var mobile = String(request.mobile || "").replace(/\D/g, "");
  var inviteToken = String(request.invitationToken || "").trim();
  if (name.length < 2 || name.length > 80 || mobile.length < 10 || mobile.length > 15 || !inviteToken) {
    return jsonResponse({status:"ERROR", message:"Valid name, mobile number and invitation link are required."});
  }
  var lock = LockService.getScriptLock();
  lock.waitLock(15000);
  try {
    var ss = SpreadsheetApp.getActiveSpreadsheet();
    var sheets = ensureRegistrationSheets_(ss);
    var invites = sheets.invites.getDataRange().getValues();
    var hash = registrationHash_(inviteToken);
    var inviteRow = -1;
    for (var i = 1; i < invites.length; i++) {
      if (String(invites[i][0]) === hash) { inviteRow = i + 1; break; }
    }
    if (inviteRow < 0) return jsonResponse({status:"ERROR", code:"INVITATION_INVALID", message:"This invitation link is invalid or has already been used."});
    var invite = invites[inviteRow - 1];
    var priorRequests = sheets.requests.getDataRange().getValues();
    var priorRejectedRow = -1;
    for (var pr = 1; pr < priorRequests.length; pr++) {
      if (String(priorRequests[pr][3]) === hash &&
          String(priorRequests[pr][2]).replace(/\\D/g, "") === mobile &&
          String(priorRequests[pr][5]).toLowerCase() === "rejected") {
        priorRejectedRow = pr + 1;
        break;
      }
    }
    var expiresAt = invite[2] instanceof Date ? invite[2] : new Date(invite[2]);
    var maxUses = Number(invite[3] || 1), used = Number(invite[4] || 0);
    if (String(invite[5]).toLowerCase() === "false" || !isFinite(expiresAt.getTime()) || expiresAt.getTime() < Date.now() || (used >= maxUses && priorRejectedRow < 0)) {
      return jsonResponse({status:"ERROR", code:"INVITATION_EXPIRED", message:"This invitation has expired or reached its use limit."});
    }
    var memberSheet = ss.getSheetByName("Members");
    var memberRows = memberSheet.getDataRange().getDisplayValues();
    var headers = memberRows[0] || [];
    var mobileIdx = findHeaderIndex(headers, ["mobile","phone","contact","mobileno","फोन","मोबाइल"], 2);
    for (var m = 1; m < memberRows.length; m++) {
      if (String(memberRows[m][mobileIdx] || "").replace(/\D/g, "") === mobile) {
        // Shared family mobile numbers are intentionally allowed.
        continue;
      }
    }
    var requestId = priorRejectedRow > 0 ? String(priorRequests[priorRejectedRow - 1][0]) : "REG_" + Utilities.getUuid();
    var newRequestRow = [requestId, name, mobile, hash, new Date(), "Pending", "", "", "", ""];
    if (priorRejectedRow > 0) sheets.requests.getRange(priorRejectedRow, 1, 1, newRequestRow.length).setValues([newRequestRow]);
    else { sheets.requests.appendRow(newRequestRow); sheets.invites.getRange(inviteRow, 5).setValue(used + 1); }
    var similarNames = [];
    var nameIdx = findHeaderIndex(headers, ["name","membername","customername","नाम","सदस्यनाम"], 1);
    for (var n = 1; n < memberRows.length; n++) {
      if (String(memberRows[n][nameIdx] || "").trim().toLowerCase() === name.toLowerCase()) {
        similarNames.push(String(memberRows[n][nameIdx] || "").trim());
      }
    }
    return jsonResponse({status:"SUCCESS", requestId:requestId, registrationStatus:"Pending", duplicateNameWarning:similarNames.length > 0, message:"Registration request submitted. Main Admin approval is pending."});
  } finally {
    lock.releaseLock();
  }
}

function getPendingRegistrations_(request) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sheets = ensureRegistrationSheets_(ss);
  var rows = sheets.requests.getDataRange().getDisplayValues();
  var pending = [];
  for (var i = 1; i < rows.length; i++) {
    if (String(rows[i][5]).toLowerCase() === "pending") {
      pending.push({requestId:rows[i][0], name:rows[i][1], mobile:rows[i][2], submittedAt:rows[i][4], status:rows[i][5]});
    }
  }
  return jsonResponse({status:"SUCCESS", registrations:pending});
}

function nextMemberIdFromSheet_(memberSheet, idColumn) {
  var values = memberSheet.getRange(2, idColumn, Math.max(1, memberSheet.getLastRow() - 1), 1).getDisplayValues();
  var best = null;
  // Keep the last issued ID outside the Members table so deleting a member never recycles its ID.
  var lastIssuedId = PropertiesService.getScriptProperties().getProperty("QI_LAST_MEMBER_ID") || "";
  var lastIssuedMatch = lastIssuedId.match(/^(.*?)(\d+)(\D*)$/);
  if (lastIssuedMatch) best = {number:Number(lastIssuedMatch[2]), prefix:lastIssuedMatch[1], suffix:lastIssuedMatch[3], width:lastIssuedMatch[2].length};
  values.forEach(function(row) {
    var id = String(row[0] || "").trim();
    var match = id.match(/^(.*?)(\d+)(\D*)$/);
    if (!match) return;
    var number = Number(match[2]);
    if (!best || number > best.number) best = {number:number, prefix:match[1], suffix:match[3], width:match[2].length};
  });
  if (!best) return "001";
  return best.prefix + String(best.number + 1).padStart(best.width, "0") + best.suffix;
}

function reviewRegistration_(request, approve) {
  var requestId = String(request.requestId || "").trim();
  if (!requestId) return jsonResponse({status:"ERROR", message:"Registration request ID is required."});
  var lock = LockService.getScriptLock();
  lock.waitLock(15000);
  try {
    var ss = SpreadsheetApp.getActiveSpreadsheet();
    var sheets = ensureRegistrationSheets_(ss);
    var rows = sheets.requests.getDataRange().getValues();
    var target = -1;
    for (var i = 1; i < rows.length; i++) if (String(rows[i][0]) === requestId) { target = i + 1; break; }
    if (target < 0) return jsonResponse({status:"ERROR", message:"Registration request was not found."});
    var record = rows[target - 1];
    if (String(record[5]).toLowerCase() !== "pending") return jsonResponse({status:"ERROR", message:"This registration request has already been reviewed."});
    var now = new Date();
    if (!approve) {
      sheets.requests.getRange(target, 6, 1, 4).setValues([["Rejected", now, "Main Admin", String(request.reason || "Please correct the details and apply again.").slice(0,500)]]);
      return jsonResponse({status:"SUCCESS", message:"Registration rejected. Applicant may correct details and reapply."});
    }
    var memberSheet = ss.getSheetByName("Members");
    var memberRows = memberSheet.getDataRange().getDisplayValues();
    var headers = memberRows[0] || [];
    var idCol = findHeaderIndex(headers, ["memberid","id","memberno","sno","serial","सदस्यid","सदस्यकोड","क्र"], 0) + 1;
    var nameCol = findHeaderIndex(headers, ["name","membername","customername","नाम","सदस्यनाम"], 1) + 1;
    var mobileCol = findHeaderIndex(headers, ["mobile","phone","contact","mobileno","फोन","मोबाइल"], 2) + 1;
    var dateCol = findHeaderIndex(headers, ["joiningdate","date","दिनांक","तारीख"], 4) + 1;
    var pinCol = findHeaderIndex(headers, ["passwordpin","password","pin","पासवर्ड","पिन"], 5) + 1;
    var statusCol = findHeaderIndex(headers, ["status","स्थिति"], 6) + 1;
    var memberId = nextMemberIdFromSheet_(memberSheet, idCol);
    var initialPin = String(Math.floor(100000 + Math.random() * 900000));
    var newRow = new Array(Math.max(headers.length, 8)).fill("");
    newRow[idCol - 1] = memberId;
    newRow[nameCol - 1] = String(record[1] || "");
    newRow[mobileCol - 1] = String(record[2] || "");
    newRow[dateCol - 1] = Utilities.formatDate(now, Session.getScriptTimeZone(), "dd-MM-yyyy");
    newRow[pinCol - 1] = initialPin;
    newRow[statusCol - 1] = "Active";
    memberSheet.appendRow(newRow);
    PropertiesService.getScriptProperties().setProperty("QI_LAST_MEMBER_ID", memberId);
    sheets.requests.getRange(target, 6, 1, 5).setValues([["Approved", now, "Main Admin", "", memberId]]);
    return jsonResponse({status:"SUCCESS", message:"Member approved and activated.", memberId:memberId, initialPin:initialPin, name:String(record[1] || "")});
  } finally {
    lock.releaseLock();
  }
}
