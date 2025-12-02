const functions = require("firebase-functions");
const admin = require("firebase-admin");

admin.initializeApp();

exports.sendPussNotification = functions.firestore
    .document("pusses/{pussId}")
    .onCreate(async (snapshot, context) => {
        const pussData = snapshot.data();
        const { senderId, receiverId } = pussData;

        try {
            // Get sender's name
            const senderDoc = await admin.firestore()
                .collection("users")
                .doc(senderId)
                .get();
            
            const senderName = senderDoc.data()?.name || "Someone";

            // Get receiver's FCM token
            const receiverDoc = await admin.firestore()
                .collection("users")
                .doc(receiverId)
                .get();
            
            const receiverToken = receiverDoc.data()?.fcmToken;

            if (!receiverToken) {
                console.log("No FCM token found for receiver:", receiverId);
                return null;
            }

            // Create notification message
            const message = {
                notification: {
                    title: "Puss Notifikation",
                    body: `${senderName} pussade dig!`,
                },
                data: {
                    type: "puss",
                    senderId: senderId,
                    senderName: senderName,
                },
                token: receiverToken,
            };

            // Send notification
            const response = await admin.messaging().send(message);
            console.log("Successfully sent notification:", response);
            return response;
        } catch (error) {
            console.error("Error sending notification:", error);
            return null;
        }
    }); 